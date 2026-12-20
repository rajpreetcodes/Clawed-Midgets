import Foundation
import Security
import SwiftUI

struct ProviderSettings: Codable {
    var endpoint = "https://api.openai.com/v1/chat/completions"
    var model = "gpt-5.4-mini"
    var key = ""

    static let presets = [
        ("OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-5.4-mini"),
        ("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openai/gpt-5.4-mini"),
        ("OpenCode Console", "https://opencode.ai/inference/openai/v1/chat/completions", "kimi-k3"),
        ("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.5-flash-lite"),
        ("Anthropic", "https://api.anthropic.com/v1/chat/completions", "claude-sonnet-4-6"),
        ("Custom", "", "")
    ]

    private static let query: [String: Any] = [
        kSecClass as String: kSecClassGenericPassword,
        kSecAttrService as String: Bundle.main.bundleIdentifier ?? "ClawedMidgets",
        kSecAttrAccount as String: "provider-v1"
    ]

    static func load() throws -> Self? {
        var request = query
        request[kSecReturnData as String] = true
        var result: CFTypeRef?
        let status = SecItemCopyMatching(request as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = result as? Data else {
            throw Problem("Unable to read the provider from Keychain.")
        }
        return try JSONDecoder().decode(Self.self, from: data)
    }

    static func remove() throws {
        let status = SecItemDelete(query as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw Problem("Unable to remove the provider from Keychain.")
        }
    }

    func save() throws {
        _ = try Network.endpoint(endpoint)
        guard model.fits(200), !key.contains("\n"), !key.contains("\r") else { throw Problem("Check the model ID and key.") }
        let attrs: [String: Any] = [
            kSecValueData as String: try JSONEncoder().encode(self),
            kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        ]
        var status = SecItemUpdate(Self.query as CFDictionary, attrs as CFDictionary)
        if status == errSecItemNotFound {
            status = SecItemAdd(Self.query.merging(attrs) { _, new in new } as CFDictionary, nil)
        }
        guard status == errSecSuccess else { throw Problem("Unable to store the provider in Keychain.") }
    }

    func generate(_ prompt: String) async throws -> Document {
        let url = try Network.endpoint(endpoint)
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if !key.clean.isEmpty { request.setValue("Bearer \(key.clean)", forHTTPHeaderField: "Authorization") }
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "model": model.clean,
            "messages": [
                ["role": "system", "content": try Exchange.instructions()],
                ["role": "user", "content": prompt]
            ]
        ])
        let data = try await Network.request(request, limit: 256 * 1024)
        guard let response = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let choices = response["choices"] as? [[String: Any]],
              let message = choices.first?["message"] as? [String: Any],
              let content = message["content"] as? String else {
            throw Problem("Expected a Chat Completions response. Check the provider endpoint.")
        }
        return try Exchange.parseResponse(content)
    }
}

enum Exchange {
    static func instructions() throws -> String {
        guard let file = Bundle.main.url(forResource: "prompt", withExtension: "txt") else {
            throw Problem("The app bundle is missing prompt.txt.")
        }
        return try String(contentsOf: file, encoding: .utf8)
    }

    static func prompt(_ request: String, current: Document?) throws -> String {
        var result = "Local date: \(Day.iso(Date()))"
        if let current { result += "\nCurrent widget:\n\(try current.json())" }
        result += "\nRequest:\n\(request.clean)"
        return result
    }

    static func parseResponse(_ raw: String) throws -> Document {
        var content = raw.clean
        if content.hasPrefix("```") && content.hasSuffix("```") {
            content = content.components(separatedBy: .newlines).dropFirst().dropLast().joined(separator: "\n")
        }
        return try Document.parse(content)
    }
}

struct SettingsView: View {
    @Environment(\.dismiss) var dismiss
    @State private var settings = ProviderSettings()
    @State private var error = ""

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Menu("Choose a preset") {
                        ForEach(ProviderSettings.presets.indices, id: \.self) { i in
                            let preset = ProviderSettings.presets[i]
                            Button(preset.0) { settings = ProviderSettings(endpoint: preset.1, model: preset.2) }
                        }
                    }
                    TextField("Full HTTPS endpoint", text: Binding(
                        get: { settings.endpoint },
                        set: { if settings.endpoint != $0 { settings.key = "" }; settings.endpoint = $0 }
                    ), axis: .vertical).keyboardType(.URL)
                    TextField("Model ID", text: $settings.model)
                    SecureField("API key (if required)", text: $settings.key)
                } header: {
                    Text("Chat Completions")
                } footer: {
                    Text("Choose a preset or edit the full endpoint and model. Use a trusted HTTPS host. Changing the endpoint clears the key. Provider credentials are stored in this device’s Keychain.")
                }
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)

                Section {
                    Button("Enable provider") { update { try settings.save() } }
                    Button("Disconnect", role: .destructive) { update { try ProviderSettings.remove() } }
                } footer: {
                    Text("Only Generate sends your request and current widget. Provider charges may apply. For ChatGPT or another assistant without an API key, use Copy prompt and Paste JSON in the editor.")
                }
                if !error.isEmpty { Text(error).foregroundStyle(.red) }
            }
            .navigationTitle("AI provider")
            .toolbar { Button("Close") { dismiss() } }
            .onAppear {
                do { settings = try ProviderSettings.load() ?? ProviderSettings() }
                catch { self.error = error.localizedDescription }
            }
        }
    }

    private func update(_ body: () throws -> Void) {
        do { try body(); dismiss() }
        catch { self.error = error.localizedDescription }
    }
}
