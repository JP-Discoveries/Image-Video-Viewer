package com.imageviewer;

import javafx.application.Platform;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Off-heap frame buffer that JavaFX uploads to the GPU directly.
 *
 * A decoder thread fills the buffer and calls {@link #present()}.  Compared with writing
 * through a PixelWriter this skips a per-pixel format conversion on every frame, and only
 * touches the scene graph from the FX thread.
 */
final class VideoSurface {

    final int width, height;
    /** The image to show; its content follows the buffer. */
    final WritableImage image;
    /** Premultiplied 0xAARRGGBB pixels, row by row without padding. */
    final IntBuffer pixels;

    private final ByteBuffer bytes;
    private final PixelBuffer<ByteBuffer> pixelBuffer;
    private final AtomicBoolean updateQueued = new AtomicBoolean();

    VideoSurface(int width, int height) {
        this.width  = width;
        this.height = height;
        bytes       = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN);
        pixels      = bytes.asIntBuffer();
        pixelBuffer = new PixelBuffer<>(width, height, bytes, PixelFormat.getByteBgraPreInstance());
        image       = new WritableImage(pixelBuffer);
    }

    /** Copy one whole frame of opaque (or already premultiplied) BGRA pixels. */
    void copyFrom(ByteBuffer frame) {
        bytes.put(0, frame, 0, Math.min(bytes.capacity(), frame.capacity()));
    }

    /** Show the current buffer content. Frames arriving faster than the screen draws are merged. */
    void present() {
        if (!updateQueued.compareAndSet(false, true)) return;
        Platform.runLater(() -> {
            updateQueued.set(false);
            pixelBuffer.updateBuffer(b -> null);   // null = the whole image changed
        });
    }
}
