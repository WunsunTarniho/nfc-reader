import Foundation

@objc public class NFCReader: NSObject {
    @objc public func echo(_ value: String) -> String {
        print(value)
        return value
    }
}
