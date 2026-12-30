/*
 * Copyright (C) 2010 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.keyboard

/**
 * This class handles key detection.
 */
open class KeyDetector {
    private val mKeyHysteresisDistanceSquared: Int
    private val mKeyHysteresisDistanceForSlidingModifierSquared: Int

    private var mKeyboard: Keyboard? = null
    private var mCorrectionX = 0
    private var mCorrectionY = 0

    constructor() : this(
        0.0f, /* keyHysteresisDistance */
        0.0f  /* keyHysteresisDistanceForSlidingModifier */
    )

    /**
     * Key detection object constructor with key hysteresis distances.
     *
     * @param keyHysteresisDistance if the pointer movement distance is smaller than this, the
     * movement will not be handled as meaningful movement. The unit is pixel.
     * @param keyHysteresisDistanceForSlidingModifier the same parameter for sliding input that
     * starts from a modifier key such as shift and symbols key.
     */
    constructor(
        keyHysteresisDistance: Float,
        keyHysteresisDistanceForSlidingModifier: Float
    ) {
        mKeyHysteresisDistanceSquared =
            (keyHysteresisDistance * keyHysteresisDistance).toInt()
        mKeyHysteresisDistanceForSlidingModifierSquared =
            (keyHysteresisDistanceForSlidingModifier * keyHysteresisDistanceForSlidingModifier)
                .toInt()
    }

    fun setKeyboard(keyboard: Keyboard?, correctionX: Float, correctionY: Float) {
        if (keyboard == null) {
            throw NullPointerException()
        }
        mCorrectionX = correctionX.toInt()
        mCorrectionY = correctionY.toInt()
        mKeyboard = keyboard
    }

    fun setCoordinatesCorrection(correctionX: Float, correctionY: Float) {
        mCorrectionX = correctionX.toInt()
        mCorrectionY = correctionY.toInt()
    }

    fun getKeyHysteresisDistanceSquared(isSlidingFromModifier: Boolean): Int {
        return if (isSlidingFromModifier) {
            mKeyHysteresisDistanceForSlidingModifierSquared
        } else {
            mKeyHysteresisDistanceSquared
        }
    }

    fun getTouchX(x: Int): Int {
        return x + mCorrectionX
    }

    // TODO: Remove vertical correction.
    fun getTouchY(y: Int): Int {
        return y + mCorrectionY
    }

    fun getKeyboard(): Keyboard? {
        return mKeyboard
    }

    open fun alwaysAllowsKeySelectionByDraggingFinger(): Boolean {
        return false
    }

    /**
     * Detect the key whose hitbox the touch point is in.
     *
     * @param x The x-coordinate of a touch point
     * @param y The y-coordinate of a touch point
     * @return the key that the touch point hits.
     */
    open fun detectHitKey(x: Int, y: Int): Key? {
        val keyboard = mKeyboard ?: return null
        val touchX = getTouchX(x)
        val touchY = getTouchY(y)

        val tracker = TouchOffsetTracker.active?.takeIf { keyboard.mId.isAlphabetKeyboard }
        val orientation = if (tracker != null) keyboard.mId.mContext?.resources?.configuration?.orientation ?: 0 else 0
        var adjusted: Key? = null
        var bestDistance = Float.MAX_VALUE
        var hasOffset = false
        var minDistance = Int.MAX_VALUE
        var primaryKey: Key? = null
        for (key in keyboard.getNearestKeys(touchX, touchY)) {
            if (tracker != null && key.code in 0..255 && key.code.toChar().isLetter()) {
                val offset = tracker.offset(orientation, key.code)
                val dx = touchX - key.x - key.width / 2f
                val dy = touchY - key.y - key.height / 2f
                if (kotlin.math.abs(dx) <= key.width * .8f && kotlin.math.abs(dy) <= key.height * .8f) {
                    hasOffset = hasOffset || offset != null
                    val xDist = dx - (offset?.x ?: 0f) * key.width * .65f
                    val yDist = dy - (offset?.y ?: 0f) * key.height * .65f
                    val distance = xDist * xDist + yDist * yDist
                    if (distance < bestDistance) {
                        bestDistance = distance
                        adjusted = key
                    }
                }
            }
            // An edge key always has its enlarged hitbox to respond to an event that occurred in
            // the empty area around the key. (@see Key#markAsLeftEdge(KeyboardParams)} etc.)
            if (!key.isOnKey(touchX, touchY)) {
                continue
            }
            val distance = key.squaredDistanceToEdge(touchX, touchY)
            if (distance > minDistance) {
                continue
            }
            // To take care of hitbox overlaps, we compare key's code here too.
            if (primaryKey == null || distance < minDistance || key.code > primaryKey.code) {
                minDistance = distance
                primaryKey = key
            }
        }
        if (hasOffset && primaryKey != null && primaryKey.code in 0..255 &&
            primaryKey.code.toChar().isLetter()) return adjusted ?: primaryKey
        return primaryKey
    }
}
