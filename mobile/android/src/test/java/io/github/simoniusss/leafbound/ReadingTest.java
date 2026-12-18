package io.github.simoniusss.leafbound;

import static org.junit.Assert.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

public class ReadingTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    static void entry(ZipOutputStream zip, String path, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    static void fixture(File file, String html) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            entry(
                    zip,
                    "META-INF/container.xml",
                    "<container><rootfile full-path='OPS/book.opf'/></container>");
            entry(
                    zip,
                    "OPS/book.opf",
                    "<package><manifest><item id='a' href='a.xhtml'/><item id='b'"
                        + " href='b%20page.xhtml'/></manifest><spine><itemref idref='b'/><itemref"
                        + " idref='a'/></spine></package>");
            entry(zip, "OPS/a.xhtml", "<html><body>Last chapter</body></html>");
            entry(zip, "OPS/b page.xhtml", html);
        }
    }

    @Test
    public void followsSpineAndDropsScripts() throws Exception {
        File book = temp.newFile();
        fixture(
                book,
                "<!DOCTYPE html><html><head><title>Hidden</title></head><body><p>First</p>"
                        + "<script>unsafe</script><p>Lights</p></body></html>");
        assertEquals(java.util.Arrays.asList("First\n\nLights", "Last chapter"), Epub.read(book));
    }

    @Test
    public void rejectsEntityExpansionAndLargeEntries() throws Exception {
        File book = temp.newFile();
        fixture(book, "<!DOCTYPE html [<!ENTITY x SYSTEM 'file:///etc/hosts'>]><html>&x;</html>");
        assertThrows(IOException.class, () -> Epub.read(book));
        assertThrows(
                IOException.class,
                () ->
                        Api.copy(
                                new ByteArrayInputStream(new byte[5]),
                                new ByteArrayOutputStream(),
                                4));
    }

    @Test
    public void roundTripsPositions() throws Exception {
        for (boolean pdf : new boolean[] {true, false})
            for (int page = 0; page < 178; page++) {
                var data = Position.write(7, page, 178, pdf, 1000);
                assertEquals(page, Position.page(data, 178, pdf));
                assertEquals("1970-01-01T00:00:01Z", data.getString("editedAt"));
                assertEquals(pdf, data.has("text"));
            }
    }
}
