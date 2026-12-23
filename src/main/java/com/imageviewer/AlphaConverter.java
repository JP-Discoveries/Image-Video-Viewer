package com.imageviewer;

import org.bytedeco.ffmpeg.avutil.AVFrame;
import org.bytedeco.ffmpeg.avutil.AVPixFmtDescriptor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.stream.IntStream;

import static org.bytedeco.ffmpeg.global.avutil.av_pix_fmt_desc_get;

/**
 * Turns decoded frames with an alpha channel into premultiplied ARGB for a {@link VideoSurface}.
 * Rows are split across CPU cores and all work buffers are reused between frames.
 * Use one instance per decoder thread.
 */
final class AlphaConverter {

    private static final int STRIPS = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() / 2));

    private final int w, h;
    private final int[][]  rows   = new int[STRIPS][];
    private final byte[][] planes = new byte[4][0];

    AlphaConverter(int w, int h) {
        this.w = w;
        this.h = h;
        for (int s = 0; s < STRIPS; s++) rows[s] = new int[w];
    }

    private interface RowFiller { void fill(int row, int[] out); }

    private void eachRow(IntBuffer dst, RowFiller filler) {
        IntStream.range(0, STRIPS).parallel().forEach(s -> {
            int[] out = rows[s];
            for (int row = h * s / STRIPS, end = h * (s + 1) / STRIPS; row < end; row++) {
                filler.fill(row, out);
                dst.put(row * w, out, 0, w);
            }
        });
    }

    /** Premultiply packed BGRA pixels with straight alpha. */
    void premultiply(ByteBuffer bgra, IntBuffer dst) {
        IntBuffer src = bgra.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        eachRow(dst, (row, out) -> {
            src.get(row * w, out, 0, w);
            for (int x = 0; x < w; x++) {
                int p = out[x], a = p >>> 24;
                if (a != 0xFF) out[x] = argbPre(a, (p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF);
            }
        });
    }

    /**
     * Convert any planar YUV+alpha frame: yuva444p (8-bit), yuva444p10le (ProRes 4444), etc.
     * Uses the pixel-format descriptor to determine chroma subsampling and bit depth.
     * BT.601 limited-range YCbCr→RGB; alpha is scaled to 8-bit for deeper formats.
     */
    void convertYuva(AVFrame frame, IntBuffer dst) {
        // Falls back to yuva444p10le (the most common ProRes alpha format) without a descriptor.
        int shiftW = 0, shiftH = 0, depth = 10;
        AVPixFmtDescriptor desc = av_pix_fmt_desc_get(frame.format());
        if (desc != null && !desc.isNull()) {
            shiftW = desc.log2_chroma_w();   // 1 = half-width (420), 0 = full (444)
            shiftH = desc.log2_chroma_h();
            depth  = desc.comp(0).depth();   // bits per sample: 8, 10, 12, 16
        }
        int chromaRows = (h + (1 << shiftH) - 1) >> shiftH;

        // Bulk-copy native planes to Java arrays (one native call each, not per pixel)
        byte[] yBuf = plane(frame, 0, h), uBuf = plane(frame, 1, chromaRows),
               vBuf = plane(frame, 2, chromaRows), aBuf = plane(frame, 3, h);
        int yStride = frame.linesize(0), uStride = frame.linesize(1),
            vStride = frame.linesize(2), aStride = frame.linesize(3);
        int cw = shiftW, ch = shiftH, down = depth - 8;
        boolean wide = depth > 8;

        eachRow(dst, (row, out) -> {
            int y0 = row * yStride, a0 = row * aStride;
            int u0 = (row >> ch) * uStride, v0 = (row >> ch) * vStride;
            for (int x = 0; x < w; x++) {
                int c = x >> cw, Y, U, V, A;
                if (wide) {
                    Y = sample16(yBuf, y0 + x * 2) >> down;
                    U = sample16(uBuf, u0 + c * 2) >> down;
                    V = sample16(vBuf, v0 + c * 2) >> down;
                    A = sample16(aBuf, a0 + x * 2) >> down;
                } else {
                    Y = yBuf[y0 + x] & 0xFF;
                    U = uBuf[u0 + c] & 0xFF;
                    V = vBuf[v0 + c] & 0xFF;
                    A = aBuf[a0 + x] & 0xFF;
                }
                Y = 298 * (Y - 16) + 128; U -= 128; V -= 128;
                out[x] = argbPre(A, clamp(Y + 409 * V), clamp(Y - 100 * U - 208 * V), clamp(Y + 516 * U));
            }
        });
    }

    private byte[] plane(AVFrame frame, int i, int rowCount) {
        int size = frame.linesize(i) * rowCount;
        if (planes[i].length != size) planes[i] = new byte[size];
        frame.data(i).get(planes[i]);
        return planes[i];
    }

    private static int sample16(byte[] b, int off) { return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8); }

    private static int clamp(int v) { v >>= 8; return v < 0 ? 0 : Math.min(v, 255); }

    private static int argbPre(int a, int r, int g, int b) {
        if (a != 0xFF) {
            r = (r * a + 127) / 255;
            g = (g * a + 127) / 255;
            b = (b * a + 127) / 255;
        }
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
