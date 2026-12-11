package com.gosu821.ebook.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProgressTest {
    @Test fun halfway() = assertEquals(50, downloadPercent(500, 1000))
    @Test fun done() = assertEquals(100, downloadPercent(1000, 1000))
    @Test fun overshootIsCapped() = assertEquals(100, downloadPercent(1200, 1000))
    @Test fun unknownSize() = assertNull(downloadPercent(500, -1))
    @Test fun zeroSize() = assertNull(downloadPercent(0, 0))
}
