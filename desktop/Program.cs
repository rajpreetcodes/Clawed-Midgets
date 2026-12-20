using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;
using QRCoder;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;

namespace ClawedMidgets;

internal static class Program
{
    [STAThread]
    static void Main()
    {
        ApplicationConfiguration.Initialize();
        using var instance = new Mutex(true, "Local\\ClawedMidgetsStudio", out var first);
        if (!first && !Studio.Testing)
        {
            MessageBox.Show("Clawed Midgets is already open. Switch to it using the taskbar.", "Clawed Midgets");
            return;
        }
        Application.Run(new Studio());
    }
}

internal sealed class Studio : Form
{
    const string Origin = "https://clawed.invalid/";
    readonly WebView2 web = new() { Dock = DockStyle.Fill, DefaultBackgroundColor = Color.FromArgb(249,249,251) };
    readonly string root;
    readonly Dictionary<int, CancellationTokenSource> jobs = new();
    static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web);
#if DEBUG
    internal static readonly bool Testing = Environment.GetCommandLineArgs().Contains("--smoke-test");
#else
    internal static readonly bool Testing = false;
#endif

    public Studio()
    {
        root = Testing ? Path.Combine(Path.GetTempPath(), "ClawedTests", Guid.NewGuid().ToString("N"))
            : Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ClawedMidgets");
        Directory.CreateDirectory(root);
        Text = "Clawed Midgets";
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        StartPosition = FormStartPosition.CenterScreen;
        ClientSize = new Size(1440, 900);
        MinimumSize = new Size(780, 580);
        var area = Screen.FromControl(this).WorkingArea;
        if (!Testing && (Width > area.Width || Height > area.Height)) WindowState = FormWindowState.Maximized;
        Controls.Add(web);
        Shown += async (_, _) => {
            try { await Initialize(); }
            catch (Exception e) {
                if (Testing) File.WriteAllText("smoke-error.txt", e.ToString());
                else MessageBox.Show("The desktop view could not start. Check that Microsoft Edge WebView2 Runtime is installed.\n\n"+e.Message, Text);
                Environment.ExitCode = 1;
                Close();
            }
        };
        FormClosing += (_, _) => { foreach (var job in jobs.Values) job.Cancel(); };
    }

    internal static Stream Asset(string name) =>
        Assembly.GetExecutingAssembly().GetManifestResourceStream(name) ?? throw new FileNotFoundException(name);

    async Task Initialize()
    {
        var env = await CoreWebView2Environment.CreateAsync(null, Path.Combine(root,"Browser"));
        await web.EnsureCoreWebView2Async(env);
        var core = web.CoreWebView2;
        core.Settings.AreDevToolsEnabled = Testing;
        core.Settings.AreDefaultContextMenusEnabled = false;
        core.Settings.IsStatusBarEnabled = false;
        core.Settings.AreHostObjectsAllowed = false;
        core.Settings.IsZoomControlEnabled = true;
        core.NewWindowRequested += (_, e) => e.Handled = true;
        core.PermissionRequested += (_, e) => e.State = CoreWebView2PermissionState.Deny;
        core.NavigationStarting += (_, e) => e.Cancel = e.Uri != Origin;
        core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All);
        core.WebResourceRequested += (_, e) => {
            string path = e.Request.Uri.StartsWith(Origin, StringComparison.Ordinal) ? e.Request.Uri[Origin.Length..] : "#";
            if (path.Length == 0) path = "index.html";
            string? mime = path switch {
                "index.html" => "text/html", "app.js" or "engine.js" => "text/javascript",
                "studio.css" => "text/css", "Clawed-Midgets.png" => "image/png", _ => null
            };
            e.Response = mime == null
                ? env.CreateWebResourceResponse(null,404,"Not Found","")
                : env.CreateWebResourceResponse(Asset(path), 200, "OK",
                    $"Content-Type: {mime}\r\nCache-Control: no-store\r\nContent-Security-Policy: default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; base-uri 'none'; form-action 'none'");
        };
        core.WebMessageReceived += Receive;
#if DEBUG
        if (Testing)
        {
            core.NavigationCompleted += async (_, _) => await SmokeTest(core);
        }
#endif
        core.Navigate(Origin);
    }

    void Reply(object response)
    {
        if (!IsDisposed && !web.IsDisposed)
            web.CoreWebView2.PostWebMessageAsJson(JsonSerializer.Serialize(response, Json));
    }

    async void Receive(object? sender, CoreWebView2WebMessageReceivedEventArgs e)
    {
        if (e.Source != Origin) return;
        int id = -1;
        try
        {
            var message = JsonNode.Parse(e.WebMessageAsJson)!.AsObject();
            id = message["id"]!.GetValue<int>();
            object? result = message["action"]!.GetValue<string>() switch {
                "load" => LoadWorkspace(),
                "save" => SaveWorkspace(message["state"]!.AsObject()),
                "settings" => SaveProvider(message),
                "copy" => Copy(message["text"]!.GetValue<string>()),
                "widgetQR" => WidgetQR(message["json"]!.GetValue<string>()),
                "installQR" => QR("https://github.com/rajpreetcodes/Clawed-Midgets/releases/download/v0.4.0/Clawed-Midgets-0.4.0.apk"),
                "export" => Export(message["json"]!.GetValue<string>()),
                "generate" => await Generate(id, message),
                "cancel" => Cancel(message["target"]!.GetValue<int>()),
                _ => throw new InvalidOperationException("Unknown operation.")
            };
            Reply(new { id, ok = true, result });
        }
        catch (Exception error)
        {
            var safe = error switch {
                OperationCanceledException => "Stopped or timed out. The previous preview is intact.",
                HttpRequestException => "The provider could not be reached. Check the endpoint and your connection.",
                JsonException => "Invalid JSON. Check the provider response or saved file.",
                CryptographicException => "Windows could not unlock the provider settings. Reconnect your provider.",
                InvalidOperationException => error.Message,
                IOException or UnauthorizedAccessException => "Could not read or write the file. Check access and free space.",
                _ => "This operation failed. Check your settings and try again."
            };
            Reply(new { id, ok = false, error = safe });
        }
    }

    string Workspace => Path.Combine(root,"workspace.json");
    string Connection => Path.Combine(root,"connection.dat");

    static void Atomic(string path, byte[] bytes)
    {
        File.WriteAllBytes(path+".tmp", bytes);
        File.Move(path+".tmp", path, true);
    }

    bool SaveWorkspace(JsonObject state)
    {
        var bytes = JsonSerializer.SerializeToUtf8Bytes(state,Json);
        if (bytes.Length > 32*1024*1024)
            throw new InvalidOperationException("History reached 32 MB. Export widgets and delete older chats to keep saving.");
        Atomic(Workspace, bytes);
        return true;
    }

    Provider GetProvider() => !File.Exists(Connection) ? new Provider()
        : JsonSerializer.Deserialize<Provider>(ProtectedData.Unprotect(File.ReadAllBytes(Connection), null,
            DataProtectionScope.CurrentUser),Json) ?? new Provider();

    object LoadWorkspace()
    {
        Provider provider;
        try { provider = GetProvider(); }
        catch (Exception e) when (e is CryptographicException or JsonException) { provider = new Provider(); }
        var examples = new Dictionary<string,JsonNode?>();
        foreach (string key in new[] { "water", "scoreboard", "checklist", "countdown", "overview" })
            examples[key] = JsonNode.Parse(Asset(key+".json"));
        using var instructions = new StreamReader(Asset("prompt.txt"));
        return new {
            state = File.Exists(Workspace) ? JsonNode.Parse(File.ReadAllBytes(Workspace)) : null,
            provider = provider.Summary, examples, instructions = instructions.ReadToEnd()
        };
    }

    object SaveProvider(JsonObject data)
    {
        var config = data["provider"]!.Deserialize<Provider>(Json)!;
        if (data["retain"]?.GetValue<bool>() == true)
        {
            var old = GetProvider();
            if (config.Endpoint != old.Endpoint) throw new InvalidOperationException("Re-enter the key for this endpoint.");
            config = config with { Key = old.Key };
        }
        config.Validate();
        Atomic(Connection, ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(config,Json), null,
            DataProtectionScope.CurrentUser));
        return config.Summary;
    }

    static bool Copy(string text) { Clipboard.SetText(text); return true; }

    static string? WidgetQR(string json)
    {
        // Keep the symbol readable on a laptop display. The file route supports the full 16 KiB.
        byte[] data = Encoding.UTF8.GetBytes(json);
        return data.Length <= 1080 ? QR("CM1:" + Convert.ToBase64String(data)) : null;
    }

    static string QR(string text)
    {
        using var data = QRCodeGenerator.GenerateQrCode(text, QRCodeGenerator.ECCLevel.M);
        using var code = new PngByteQRCode(data);
        return "data:image/png;base64," + Convert.ToBase64String(code.GetGraphic(6));
    }

    bool Export(string json)
    {
        using var picker = new SaveFileDialog { FileName = "widget.json", Filter = "Widget JSON|*.json",
            AddExtension = true, DefaultExt = "json", OverwritePrompt = true };
        if (picker.ShowDialog(this) != DialogResult.OK) return false;
        File.WriteAllText(picker.FileName, json, new UTF8Encoding(false));
        return true;
    }

    bool Cancel(int target)
    {
        if (jobs.TryGetValue(target,out var source)) source.Cancel();
        return true;
    }

    async Task<string> Generate(int id, JsonObject data)
    {
        var config = GetProvider();
        var prompt = data["prompt"]!.GetValue<string>();
        var system = data["system"]!.GetValue<string>();
        using var source = new CancellationTokenSource(TimeSpan.FromMinutes(3));
        jobs.Add(id, source);
        try {
            return await config.Run(system, prompt,
                line => Reply(new { id, activity = line }), source.Token);
        }
        finally { jobs.Remove(id); }
    }

#if DEBUG
    async Task SmokeTest(CoreWebView2 core)
    {
        try {
            Environment.ExitCode = 1;
            // Exercise both accessibility settings in the isolated test WebView only.
            var motion = Environment.GetEnvironmentVariable("CM_TEST_MOTION") == "reduce" ? "reduce" : "no-preference";
            await core.CallDevToolsProtocolMethodAsync("Emulation.setEmulatedMedia",
                JsonSerializer.Serialize(new { features = new[] { new { name="prefers-reduced-motion", value=motion } } }));
            var tests = File.ReadAllText("tests/smoke.js").Replace("TEST_ENDPOINT",
                JsonSerializer.Serialize(Environment.GetEnvironmentVariable("CM_TEST_URL")));
            await core.ExecuteScriptAsync(tests);
            for (var i=0; i<360; i++) {
                await Task.Delay(150);
                var status = await core.ExecuteScriptAsync("window.testResult || ''");
                if (status == "\"\"") continue;
                File.WriteAllText("smoke-result.txt",status);
                if (status == JsonSerializer.Serialize("passed " + motion)) Environment.ExitCode = 0;
                break;
            }
            await using var screenshot = File.Create("smoke.png");
            await core.CapturePreviewAsync(CoreWebView2CapturePreviewImageFormat.Png,screenshot);
        }
        catch(Exception e) { File.WriteAllText("smoke-error.txt",e.ToString()); Environment.ExitCode=1; }
        Close();
    }
#endif
}
