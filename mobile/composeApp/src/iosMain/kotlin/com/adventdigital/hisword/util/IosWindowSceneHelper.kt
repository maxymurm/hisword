package com.adventdigital.hisword.util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene

/**
 * Multi-window / iPad / iPhone Duo safe UIWindowScene resolver.
 * Never uses `UIScreen.main`, `UIApplication.sharedApplication.keyWindow`, `windows.first`,
 * `UIDevice.userInterfaceIdiom`, or `statusBarOrientation` (Apple iPhone Duo checklist §2).
 */
object IosWindowSceneHelper {

    fun activeKeyWindow(): UIWindow? {
        val scenes = UIApplication.sharedApplication.connectedScenes
        val windowScenes = scenes.mapNotNull { it as? UIWindowScene }
        val activeScene = windowScenes.firstOrNull {
            it.activationState == UISceneActivationStateForegroundActive
        } ?: windowScenes.firstOrNull() ?: return null

        val windows = activeScene.windows.mapNotNull { it as? UIWindow }
        return windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
    }

    fun topMostViewController(): UIViewController? {
        var vc = activeKeyWindow()?.rootViewController ?: return null
        while (vc.presentedViewController != null) {
            vc = vc.presentedViewController!!
        }
        return vc
    }

    @OptIn(ExperimentalForeignApi::class)
    fun presentActivityController(controller: UIActivityViewController) {
        val presenter = topMostViewController() ?: return
        // Anchor popover on the active window's view bounds so iPad / Duo never crash
        controller.popoverPresentationController?.let { popover ->
            presenter.view?.let { anchorView ->
                popover.sourceView = anchorView
                anchorView.bounds.useContents {
                    popover.sourceRect = CGRectMake(size.width / 2.0, size.height / 2.0, 1.0, 1.0)
                }
                popover.permittedArrowDirections = 0uL
            }
        }
        presenter.presentViewController(controller, animated = true, completion = null)
    }
}
