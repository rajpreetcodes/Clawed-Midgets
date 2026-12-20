import Foundation

private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

enum Network {
    static func endpoint(_ input: String) throws -> URL {
        guard let url = URL(string: input.clean), url.scheme?.lowercased() == "https",
              let host = url.host, !host.isEmpty, url.user == nil, url.password == nil, url.fragment == nil else {
            throw Problem("Enter a full HTTPS URL with no embedded username, password or fragment.")
        }
        return url
    }

    static func request(_ request: URLRequest, limit: Int) async throws -> Data {
        let config = URLSessionConfiguration.ephemeral
        config.httpCookieStorage = nil
        config.urlCredentialStorage = nil
        config.timeoutIntervalForRequest = 20
        config.timeoutIntervalForResource = 60
        let session = URLSession(configuration: config, delegate: NoRedirect(), delegateQueue: nil)
        defer { session.invalidateAndCancel() }
        let (stream, response) = try await session.bytes(for: request)
        guard let http = response as? HTTPURLResponse else { throw Problem("Invalid HTTP response.") }
        switch http.statusCode {
        case 200..<300: break
        case 300..<400: throw Problem("Redirect refused. Enter the final HTTPS endpoint.")
        case 401, 403: throw Problem("Access denied. Check the key and permissions.")
        case 429: throw Problem("Request limit reached. Try again later.")
        default: throw Problem("Request failed (HTTP \(http.statusCode)). Check the URL or model.")
        }
        var data = Data()
        for try await byte in stream {
            guard data.count < limit else { throw Problem("Response too large.") }
            data.append(byte)
        }
        return data
    }

    static func fetchFeed(_ url: URL) async throws -> String {
        struct Snapshot: Decodable { var text: String }
        let data = try await request(URLRequest(url: url, timeoutInterval: 12), limit: 16_384)
        guard let snapshot = try? JSONDecoder().decode(Snapshot.self, from: data), snapshot.text.fits(240) else {
            throw Problem("Expected a JSON object with a text string of 1–240 characters.")
        }
        return snapshot.text
    }
}
