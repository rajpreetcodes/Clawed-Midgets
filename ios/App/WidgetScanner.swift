import SwiftUI
import VisionKit
import Vision
import AVFoundation

struct WidgetScanner: UIViewControllerRepresentable {
    let finish: (Result<Document, Error>) -> Void

    static func available() async -> Bool {
        guard DataScannerViewController.isSupported,
              await AVCaptureDevice.requestAccess(for: .video) else { return false }
        return DataScannerViewController.isAvailable
    }

    func makeCoordinator() -> Coordinator { Coordinator(finish) }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.qr])],
            recognizesMultipleItems: false, isHighlightingEnabled: true)
        let coordinator = context.coordinator
        scanner.delegate = coordinator
        DispatchQueue.main.async { [weak scanner] in
            guard let scanner, scanner.delegate != nil else { return }
            do { try scanner.startScanning() }
            catch { coordinator.complete(scanner, .failure(error)) }
        }
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.delegate = nil
        scanner.stopScanning()
    }

    @MainActor final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        private var finish: ((Result<Document, Error>) -> Void)?
        init(_ finish: @escaping (Result<Document, Error>) -> Void) { self.finish = finish }

        func complete(_ scanner: DataScannerViewController, _ result: Result<Document, Error>) {
            guard let callback = finish else { return }
            finish = nil
            scanner.stopScanning()
            callback(result)
        }

        func dataScanner(_ scanner: DataScannerViewController, didAdd items: [RecognizedItem],
                         allItems: [RecognizedItem]) {
            for case .barcode(let barcode) in items {
                if let code = barcode.payloadStringValue {
                    complete(scanner, Result { try Document.fromQR(code) })
                    return
                }
            }
        }

        func dataScanner(_ scanner: DataScannerViewController,
                         becameUnavailableWithError error: DataScannerViewController.ScanningUnavailable) {
            complete(scanner, .failure(error))
        }
    }
}
