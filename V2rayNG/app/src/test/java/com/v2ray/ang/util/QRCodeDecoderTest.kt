package com.v2ray.ang.util

import org.junit.Assert.assertEquals
import org.junit.Test

class QRCodeDecoderTest {
    @Test
    fun largeCameraImagesAreDownsampledToAReasonableDecodeSize() {
        assertEquals(8, calculateQrImageSampleSize(12000, 9000, 2048))
        assertEquals(2, calculateQrImageSampleSize(4000, 3000, 2048))
        assertEquals(1, calculateQrImageSampleSize(1920, 1080, 2048))
    }
}
