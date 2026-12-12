// Photos to ask the AI about (D-061). A photo is made smaller on the phone, then sent once with the
// question and never saved. A camera photo stays in memory only.
// Mirrors android/.../photo/PhotoPrep.kt.

import SwiftUI
import UIKit

/// The longest side, in pixels, a photo is sent at: enough to read a sign or a page.
let photoLongestSide: CGFloat = 1280

/// The most a prepared photo may weigh; the server takes up to 1 MB.
let maxPhotoBytes = 900 * 1024

/// The photo as a JPEG no larger than `photoLongestSide` on its longest side, the right way up, or
/// nil if it could not be made small enough.
func preparePhoto(_ image: UIImage) -> Data? {
    let size = image.size
    let longest = max(size.width, size.height)
    guard longest > 0 else { return nil }
    let scale = min(1, photoLongestSide / longest)
    let target = CGSize(width: max(1, (size.width * scale).rounded()), height: max(1, (size.height * scale).rounded()))
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    format.opaque = true
    // Drawing turns it the right way up and drops what the camera wrote about the place it was taken.
    let small = UIGraphicsImageRenderer(size: target, format: format).image { _ in
        image.draw(in: CGRect(origin: .zero, size: target))
    }
    var quality: CGFloat = 0.82
    while quality >= 0.4 {
        if let data = small.jpegData(compressionQuality: quality), data.count <= maxPhotoBytes { return data }
        quality -= 0.12
    }
    return nil
}

/// The iPhone's own camera screen. The photo comes back in memory and is never written anywhere.
struct CameraPicker: UIViewControllerRepresentable {
    let onPhoto: (UIImage?) -> Void

    static var available: Bool { UIImagePickerController.isSourceTypeAvailable(.camera) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onPhoto) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onPhoto: (UIImage?) -> Void
        init(_ onPhoto: @escaping (UIImage?) -> Void) { self.onPhoto = onPhoto }

        func imagePickerController(_ picker: UIImagePickerController,
                                   didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            onPhoto(info[.originalImage] as? UIImage)
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onPhoto(nil) }
    }
}
