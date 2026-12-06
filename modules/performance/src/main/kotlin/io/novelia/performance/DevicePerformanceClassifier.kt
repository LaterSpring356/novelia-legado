// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.performance

object DevicePerformanceClassifier {
    fun classify(lowRamDevice: Boolean, memoryClassMb: Int): DevicePerformanceTier = when {
        lowRamDevice || memoryClassMb in 1..191 -> DevicePerformanceTier.LOW
        memoryClassMb >= 384 -> DevicePerformanceTier.HIGH
        else -> DevicePerformanceTier.STANDARD
    }
}
