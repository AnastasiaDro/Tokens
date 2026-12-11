package com.cerebus.tokens.kmp.spike

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.darwin.NSObject
import platform.posix.memcpy

/** Presents the system photo picker without requesting photo-library access. */
@OptIn(ExperimentalForeignApi::class)
internal class IosPhotoPicker {
    private var delegate: GalleryDelegate? = null
    private var cameraDelegate: CameraDelegate? = null

    val cameraAvailable: Boolean
        get() = UIImagePickerController.isSourceTypeAvailable(
            UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

    fun open(onSelected: (ByteArray?) -> Unit) {
        val presenting = presentingController() ?: run {
            onSelected(null)
            return
        }
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter()
            selectionLimit = SINGLE_SELECTION
        }
        val picker = PHPickerViewController(configuration)
        delegate = GalleryDelegate { bytes ->
            delegate = null
            onSelected(bytes)
        }
        picker.delegate = delegate
        presenting.presentViewController(picker, animated = true, completion = null)
    }

    fun openCamera(onSelected: (ByteArray?) -> Unit) {
        if (!cameraAvailable) {
            onSelected(null)
            return
        }
        val presenting = presentingController() ?: run {
            onSelected(null)
            return
        }
        val picker = UIImagePickerController().apply {
            sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        }
        cameraDelegate = CameraDelegate { bytes ->
            cameraDelegate = null
            onSelected(bytes)
        }
        picker.delegate = cameraDelegate
        presenting.presentViewController(picker, animated = true, completion = null)
    }

    private fun presentingController(): platform.UIKit.UIViewController? {
        var presenting = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return null
        while (presenting.presentedViewController != null) {
            presenting = requireNotNull(presenting.presentedViewController)
        }
        return presenting
    }

    private class GalleryDelegate(private val finish: (ByteArray?) -> Unit) : NSObject(),
        PHPickerViewControllerDelegateProtocol {
        override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
            picker.dismissViewControllerAnimated(true, completion = null)
            val result = didFinishPicking.firstOrNull() as? PHPickerResult
            if (result == null) {
                finish(null)
                return
            }
            result.itemProvider.loadDataRepresentationForTypeIdentifier(IMAGE_TYPE_IDENTIFIER) { data, _ ->
                val jpeg = data?.let { UIImage(data = it) }?.let {
                    UIImageJPEGRepresentation(it, JPEG_QUALITY)
                }
                finish(jpeg?.toByteArray())
            }
        }
    }

    private class CameraDelegate(private val finish: (ByteArray?) -> Unit) : NSObject(),
        UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
        override fun imagePickerController(picker: UIImagePickerController,
            didFinishPickingMediaWithInfo: Map<Any?, *>) {
            val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
            picker.dismissViewControllerAnimated(true, completion = null)
            finish(image?.let { UIImageJPEGRepresentation(it, JPEG_QUALITY) }?.toByteArray())
        }

        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
            picker.dismissViewControllerAnimated(true, completion = null)
            finish(null)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    if (length == ZERO_LENGTH) return byteArrayOf()
    val result = ByteArray(length.toInt())
    result.usePinned { pinned -> memcpy(pinned.addressOf(FIRST_BYTE), bytes, length) }
    return result
}

private const val SINGLE_SELECTION = 1L
private const val IMAGE_TYPE_IDENTIFIER = "public.image"
private const val JPEG_QUALITY = 0.88
private const val ZERO_LENGTH = 0uL
private const val FIRST_BYTE = 0
