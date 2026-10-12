import UIKit

enum ViewControllerUtils {
    /// Where to present system UI from. Not the window's root: DartNative
    /// shows its sheets as presented controllers, and UIKit won't let a
    /// controller that is already presenting present something else. So walk
    /// up to whatever is on top.
    static func rootViewController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes.first { $0 is UIWindowScene } as? UIWindowScene
        var top = scene?.windows.first { $0.isKeyWindow }?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}
