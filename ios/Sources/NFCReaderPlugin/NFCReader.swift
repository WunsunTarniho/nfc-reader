import Capacitor
import CoreNFC

@objc(NFCReaderPlugin)
public class NFCReaderPlugin: CAPPlugin, NFCTagReaderSessionDelegate {
    private var nfcSession: NFCTagReaderSession?
    private var isScanning = false
    private var lastProcessedTagId: String?
    private var lastProcessedTime: TimeInterval = 0
    private let debounceTimeMs: TimeInterval = 1000
    
    @objc func startScan(_ call: CAPPluginCall) {
        guard NFCTagReaderSession.readingAvailable else {
            call.reject("NFC not supported on this device")
            return
        }
        
        if isScanning {
            call.reject("NFC scan is already running")
            return
        }
        
        DispatchQueue.main.async {
            self.nfcSession = NFCTagReaderSession(
                pollingOption: [.iso14443, .iso15693, .iso18092],
                delegate: self,
                queue: nil
            )
            
            self.nfcSession?.alertMessage = "Hold your iPhone near the NFC tag"
            self.nfcSession?.begin()
            self.isScanning = true
            
            let result = ["message": "NFC scan started"]
            call.resolve(result)
        }
    }
    
    @objc func stopScan(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            if self.isScanning {
                self.nfcSession?.invalidate()
                self.nfcSession = nil
                self.isScanning = false
            }
            call.resolve()
        }
    }
    
    // MARK: - NFCTagReaderSessionDelegate
    
    public func tagReaderSessionDidBecomeActive(_ session: NFCTagReaderSession) {
        print("NFC session became active")
    }
    
    public func tagReaderSession(_ session: NFCTagReaderSession, didInvalidateWithError error: Error) {
        print("NFC session invalidated: \(error.localizedDescription)")
        self.isScanning = false
        self.nfcSession = nil
    }
    
    public func tagReaderSession(_ session: NFCTagReaderSession, didDetect tags: [NFCTag]) {
        guard let tag = tags.first else { return }
        
        session.connect(to: tag) { [weak self] (error: Error?) in
            if let error = error {
                print("Connection error: \(error.localizedDescription)")
                session.invalidate(errorMessage: "Failed to connect to NFC tag")
                return
            }
            
            self?.processTag(tag, session: session)
        }
    }
    
    private func processTag(_ tag: NFCTag, session: NFCTagReaderSession) {
        var tagData: [String: Any] = [:]
        var currentTagId: String = ""
        
        switch tag {
        case .miFare(let miFareTag):
            currentTagId = miFareTag.identifier.hexadecimal
            tagData["id"] = currentTagId
            tagData["type"] = "miFare"
            tagData["techList"] = ["NFCMiFareTag"]
            
        case .iso7816(let iso7816Tag):
            currentTagId = iso7816Tag.identifier.hexadecimal
            tagData["id"] = currentTagId
            tagData["type"] = "iso7816"
            tagData["techList"] = ["NFCISO7816Tag"]
            
            // Read NDEF if available
            if let ndefTag = iso7816Tag as? NFCNDEFTag {
                self.readNDEFMessage(from: ndefTag, tagData: &tagData)
                return
            }
            
        case .iso15693(let iso15693Tag):
            currentTagId = iso15693Tag.identifier.hexadecimal
            tagData["id"] = currentTagId
            tagData["type"] = "iso15693"
            tagData["techList"] = ["NFCISO15693Tag"]
            
            // Read NDEF if available
            if let ndefTag = iso15693Tag as? NFCNDEFTag {
                self.readNDEFMessage(from: ndefTag, tagData: &tagData)
                return
            }
            
        case .feliCa(let feliCaTag):
            currentTagId = feliCaTag.currentIDm.hexadecimal
            tagData["id"] = currentTagId
            tagData["type"] = "feliCa"
            tagData["techList"] = ["NFCFeliCaTag"]
            
        @unknown default:
            session.invalidate(errorMessage: "Tag type not supported")
            return
        }
        
        // Check debouncing
        if self.shouldProcessTag(currentTagId: currentTagId) {
            self.notifyListeners("tagDiscovered", data: tagData)
        }
        
        session.invalidate()
    }
    
    private func readNDEFMessage(from ndefTag: NFCNDEFTag, tagData: inout [String: Any]) {
        ndefTag.queryNDEFStatus { [weak self] (status: NFCNDEFStatus, capacity: Int, error: Error?) in
            guard let self = self else { return }
            
            if let error = error {
                print("Query NDEF error: \(error.localizedDescription)")
                self.finalizeTagProcessing(with: tagData)
                return
            }
            
            if status == .readWrite || status == .readOnly {
                ndefTag.readNDEF { (message: NFCNDEFMessage?, error: Error?) in
                    if let message = message {
                        tagData["ndefMessage"] = self.convertNDEFMessageToArray(message)
                    }
                    self.finalizeTagProcessing(with: tagData)
                }
            } else {
                self.finalizeTagProcessing(with: tagData)
            }
        }
    }
    
    private func finalizeTagProcessing(with tagData: [String: Any]) {
        if let currentTagId = tagData["id"] as? String {
            self.lastProcessedTagId = currentTagId
            self.lastProcessedTime = Date().timeIntervalSince1970 * 1000
        }
        
        DispatchQueue.main.async {
            self.notifyListeners("tagDiscovered", data: tagData)
            self.nfcSession?.invalidate()
        }
    }
    
    private func shouldProcessTag(currentTagId: String) -> Bool {
        let currentTime = Date().timeIntervalSince1970 * 1000
        
        if let lastId = lastProcessedTagId,
            lastId == currentTagId,
            (currentTime - lastProcessedTime) < debounceTimeMs {
            print("Duplicate tag detected, skipping: \(currentTagId)")
            return false
        }
        
        return true
    }
    
    private func convertNDEFMessageToArray(_ message: NFCNDEFMessage) -> [[String: Any]] {
        var recordsArray: [[String: Any]] = []
        
        for record in message.records {
            var recordDict: [String: Any] = [:]
            recordDict["tnf"] = record.typeNameFormat.rawValue
            recordDict["type"] = record.type.map { Int($0) }
            recordDict["id"] = record.identifier.map { Int($0) }
            recordDict["payload"] = record.payload.map { Int($0) }
            
            // Parse text records
            if record.typeNameFormat == .nfcWellKnown, record.type.count == 1, record.type[0] == 0x54 { // "T"
                if let text = self.parseTextRecord(from: record.payload) {
                    recordDict["text"] = text
                }
            }
            
            recordsArray.append(recordDict)
        }
        
        return recordsArray
    }
    
    private func parseTextRecord(from payload: Data) -> String? {
        guard payload.count > 1 else { return nil }
        
        let statusByte = payload[0]
        let encoding: String.Encoding = (statusByte & 0x80) == 0 ? .utf8 : .utf16
        let languageCodeLength = Int(statusByte & 0x3F)
        
        guard payload.count > languageCodeLength + 1 else { return nil }
        
        let textData = payload.subdata(in: (languageCodeLength + 1)..<payload.count)
        return String(data: textData, encoding: encoding)
    }
}

// Extension for converting Data to Hex String
extension Data {
    var hexadecimal: String {
        return map { String(format: "%02X", $0) }.joined()
    }
}