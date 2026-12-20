using System.Diagnostics;
using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;

namespace ClawedMidgets;

sealed record Provider(string Mode = "offline", string Name = "Offline", string Endpoint = "",
                       string Model = "", string Key = "")
{
    public object Summary => new { Mode, Name, Endpoint, Model, hasKey = Key.Length > 0 };

    public void Validate()
    {
        if (Mode is "offline" or "cli" or "manual") return;
        if (Mode != "api" || !Uri.TryCreate(Endpoint,UriKind.Absolute,out var uri) ||
            !(uri.Scheme == "https" || (uri.Scheme == "http" && uri.IsLoopback)) ||
            uri.UserInfo != "" || uri.Fragment != "" || uri.Query != "" || string.IsNullOrWhiteSpace(Model) ||
            Key.Contains('\n') || Key.Contains('\r'))
            throw new InvalidOperationException("Use a full HTTPS endpoint and model ID. HTTP is allowed for localhost only.");
    }

    public async Task<string> Run(string system, string prompt, Action<string> log, CancellationToken token)
    {
        Validate();
        if (Mode == "cli") return await OpenCode(system+"\n\nUser context and request:\n"+prompt,log,token);
        if (Mode != "api") throw new InvalidOperationException("Connect an AI provider first.");
        var url = new Uri(Endpoint);
        log("POST " + url.GetLeftPart(UriPartial.Path));
        using var client = new HttpClient(new HttpClientHandler { AllowAutoRedirect=false, UseCookies=false });
        using var request = new HttpRequestMessage(HttpMethod.Post,url);
        if (Key != "") request.Headers.Authorization = new AuthenticationHeaderValue("Bearer",Key);
        var body = new { model=Model, messages=new[] {
            new {role="system", content=system}, new {role="user", content=prompt}
        } };
        request.Content = new StringContent(JsonSerializer.Serialize(body), Encoding.UTF8, "application/json");
        using var response = await client.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,token);
        if (!response.IsSuccessStatusCode)
            throw new InvalidOperationException($"Provider returned HTTP {(int)response.StatusCode}. Check the URL, model, key and quota.");
        await response.Content.LoadIntoBufferAsync(512*1024,token);
        var envelope = JsonNode.Parse(await response.Content.ReadAsStringAsync(token));
        return envelope?["choices"]?[0]?["message"]?["content"]?.GetValue<string>()
            ?? throw new InvalidOperationException("Expected a Chat Completions response. Check the endpoint.");
    }

    // Use an executable and constant arguments. No shell, command templates or generated code.
    static async Task<string> OpenCode(string prompt, Action<string> log, CancellationToken token)
    {
        var dirs = (Environment.GetEnvironmentVariable("PATH") ?? "").Split(';')
            .Select(dir=>dir.Trim(' ','"')).Where(Path.IsPathFullyQualified);
        var candidates = dirs.SelectMany(dir=>new[] {
            Path.Combine(dir,"opencode.exe"),
            Path.Combine(dir,"node_modules","opencode-ai","bin","opencode.exe")
        }).Append(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),".opencode","bin","opencode.exe"));
        var file = candidates.FirstOrDefault(File.Exists) ??
            throw new InvalidOperationException("Install OpenCode and restart Clawed Midgets, or pick another provider.");
        log("opencode run --format json --pure");
        var work = Directory.CreateTempSubdirectory("cm-chat-");
        using var process = new Process {
            StartInfo = new ProcessStartInfo(file, "run --format json --pure") {
                WorkingDirectory = work.FullName,
                RedirectStandardInput = true, RedirectStandardOutput = true, RedirectStandardError = true,
                StandardInputEncoding = new UTF8Encoding(false), StandardOutputEncoding = Encoding.UTF8,
                UseShellExecute = false, CreateNoWindow = true
            }
        };
        process.StartInfo.Environment["OPENCODE_PERMISSION"] = "{\"*\":\"deny\"}";
        try {
            process.Start();
            using var stop = token.Register(() => { try { if (!process.HasExited) process.Kill(true); } catch (InvalidOperationException) {} });
            var drain = process.StandardError.BaseStream.CopyToAsync(Stream.Null,token);
            await process.StandardInput.WriteAsync(prompt.AsMemory(),token);
            process.StandardInput.Close();
            var result = new StringBuilder();
            while (await process.StandardOutput.ReadLineAsync(token) is string line)
            {
                if (string.IsNullOrWhiteSpace(line)) continue;
                var part = JsonNode.Parse(line);
                switch (part?["type"]?.GetValue<string>())
                {
                    case "text": result.Append(part["part"]?["text"]?.GetValue<string>()); break;
                    case "tool_use": log("OpenCode tool · " + part["part"]?["tool"]?.GetValue<string>()); break;
                    case "error": throw new InvalidOperationException("OpenCode failed. Check its model and sign-in.");
                }
                if (result.Length > 65536) throw new InvalidOperationException("The model reply was too large.");
            }
            await process.WaitForExitAsync(token);
            await drain;
            if (process.ExitCode != 0 || result.Length == 0)
                throw new InvalidOperationException("No reply from OpenCode. Check its model and sign-in.");
            return result.ToString();
        }
        finally {
            try { if (!process.HasExited) process.Kill(true); } catch (InvalidOperationException) {}
            try { work.Delete(); } catch (IOException) {}
        }
    }
}
