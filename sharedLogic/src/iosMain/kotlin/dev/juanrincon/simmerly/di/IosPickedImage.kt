package dev.juanrincon.simmerly.di

import dev.juanrincon.simmerly.timeline.domain.PickedImage
import platform.Foundation.NSData

/** Builds a [PickedImage] from photo bytes chosen on iOS. */
@Suppress("unused") // Used from Swift
object IosPickedImage {
    fun from(data: NSData, extension: String): PickedImage = PickedImage(data.toByteArray(), extension)
}
