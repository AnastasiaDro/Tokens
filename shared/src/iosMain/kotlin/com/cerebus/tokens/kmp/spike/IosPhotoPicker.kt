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
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIPresentationController
import platform.UIKit.presentationController
import platform.darwin.NSObject
import platform.posix.memcpy
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import presentation.photo.ImageSource

/** Presents the system photo picker without requesting photo-library access. */
@OptIn(ExperimentalForeignApi::class)
internal class IosPhotoPicker {
    private var delegate: GalleryDelegate? = null
    private var cameraDelegate: CameraDelegate? = null

    private var onSelected: ((Result<ByteArray?>) -> Unit)? = null

    fun open(source: ImageSource, onSelected: (Result<ByteArray?>) -> Unit) {
        this.onSelected = onSelected
        when (source) {
            ImageSource.GALLERY -> openGallery()
            ImageSource.CAMERA -> openCamera()
        }
    }

    fun detach() {
        onSelected = null
    }

    private fun finish(result: Result<ByteArray?>) {
        val notify = onSelected
        onSelected = null
        notify?.invoke(result)
    }

    private fun openGallery() {
        val presenting = presentingController() ?: run {
            finish(Result.failure(IllegalStateException("Photo picker unavailable")))
            return
        }
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter()
            selectionLimit = SINGLE_SELECTION
        }
        val picker = PHPickerViewController(configuration)
        val current = GalleryDelegate()
        current.finish = { result ->
            dispatch_async(dispatch_get_main_queue()) {
                if (delegate === current) {
                    delegate = null
                    finish(result)
                }
            }
        }
        delegate = current
        picker.delegate = current
        picker.presentationController?.delegate = current
        presenting.presentViewController(picker, animated = true, completion = null)
    }

    private fun openCamera() {
        if (!cameraAvailable) {
            finish(Result.failure(IllegalStateException("Photo picker unavailable")))
            return
        }
        val presenting = presentingController() ?: run {
            finish(Result.failure(IllegalStateException("Photo picker unavailable")))
            return
        }
        val picker = UIImagePickerController().apply {
            sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        }
        val current = CameraDelegate()
        current.finish = { result ->
            if (cameraDelegate === current) {
                cameraDelegate = null
                finish(result)
            }
        }
        cameraDelegate = current
        picker.delegate = current
        presenting.presentViewController(picker, animated = true, completion = null)
    }

    private fun presentingController(): platform.UIKit.UIViewController? {
        var presenting = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return null
        while (presenting.presentedViewController != null) {
            presenting = requireNotNull(presenting.presentedViewController)
        }
        return presenting
    }

    companion object {
        val cameraAvailable: Boolean
            get() = UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera,
            )
    }

    private class GalleryDelegate : NSObject(),
        PHPickerViewControllerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
        lateinit var finish: (Result<ByteArray?>) -> Unit
        private var finishing = false

        override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
            if (finishing) return
            finishing = true
            finish(Result.success(null))
        }

        override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
            if (finishing) return
            finishing = true
            picker.dismissViewControllerAnimated(true) {
                val result = didFinishPicking.firstOrNull() as? PHPickerResult
                if (result == null) {
                    finish(Result.success(null))
                } else {
                    result.itemProvider.loadDataRepresentationForTypeIdentifier(IMAGE_TYPE_IDENTIFIER) { data, _ ->
                        finish(data?.let { UIImage(data = it) }.toPhotoResult())
                    }
                }
            }
        }
    }

    private class CameraDelegate : NSObject(),
        UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
        lateinit var finish: (Result<ByteArray?>) -> Unit

        override fun imagePickerController(picker: UIImagePickerController,
            didFinishPickingMediaWithInfo: Map<Any?, *>) {
            val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
            picker.dismissViewControllerAnimated(true) { finish(image.toPhotoResult()) }
        }

        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
            picker.dismissViewControllerAnimated(true) { finish(Result.success(null)) }
        }
    }
}

private fun UIImage?.toPhotoResult(): Result<ByteArray?> {
    val bytes = this?.let { UIImageJPEGRepresentation(it, JPEG_QUALITY) }?.toByteArray()
    return if (bytes != null && bytes.isNotEmpty()) Result.success(bytes)
    else Result.failure(IllegalStateException("Selected image cannot be decoded"))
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
