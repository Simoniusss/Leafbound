package io.github.simoniusss.leafbound;

import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import java.io.*;
import java.util.List;

final class Document implements Closeable {
    private final PdfRenderer renderer;
    final List<String> pages;
    final int count;

    Document(File file, boolean pdf) throws Exception {
        if (pdf) {
            ParcelFileDescriptor fd =
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            try {
                renderer = new PdfRenderer(fd);
            } catch (Exception e) {
                fd.close();
                throw e;
            }
            pages = null;
            count = renderer.getPageCount();
            if (count < 1) {
                close();
                throw new IOException();
            }
        } else {
            renderer = null;
            pages = Epub.read(file);
            count = pages.size();
        }
    }

    static void validate(File file, boolean pdf) throws Exception {
        try (Document ignored = new Document(file, pdf)) {
            /* Validate before publishing. */
        }
    }

    Bitmap render(int index) {
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            double ratio = (double) page.getHeight() / page.getWidth();
            int width = (int) Math.min(1600, 2400 / ratio);
            int height = (int) (width * ratio);
            if (width < 1 || height < 1) throw new IllegalArgumentException();
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.WHITE);
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return bitmap;
        }
    }

    public void close() {
        if (renderer != null) renderer.close();
    }
}
