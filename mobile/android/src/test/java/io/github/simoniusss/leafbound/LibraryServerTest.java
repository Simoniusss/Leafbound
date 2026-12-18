package io.github.simoniusss.leafbound;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class LibraryServerTest {
    private static final String ID = "f55c3cc8-4b3b-439c-b93f-eb1a7cd84494";
    private static final String RESPONSE =
        "{\"product\":\"bookorbit\",\"protocolVersion\":1,\"instanceId\":\"" + ID + "\"}";

    @Test public void acceptsLocalAndRemoteOrigins() {
        assertEquals("https://shelf.local", new LibraryServer(" HTTPS://Shelf.LOCAL:443/ ").origin);
        assertEquals("https://192.168.10.2:6443", new LibraryServer("https://192.168.10.2:6443/").origin);
        assertEquals("https://[fd00::1]:8443", new LibraryServer("https://[fd00::1]:8443").origin);
        assertTrue(new LibraryServer("https://books").allows("https://books:443/read/1?q=a#b"));
    }

    @Test public void rejectsUnsafeOrAmbiguousAddresses() {
        for (String value : new String[] {"", "http://books", "https:books", "javascript:alert(1)",
                "https://books/test", "https://books/#token", "https://books?password=123",
                "https://user@books", "https://books:0", "https://books:65536", "https://books:",
                "https://books%00.com", "https://books\\@example.org", "https://127.1", "https://12345678",
                "https://010.1.1.1", "https://0x7f000001", "https://1.2.3.999", "file:///data"}) {
            assertThrows(value, IllegalArgumentException.class, () -> new LibraryServer(value));
        }
    }

    @Test public void restrictsNavigationAndResourcesToOneOrigin() {
        LibraryServer server = new LibraryServer("https://books.local:8443");
        assertTrue(server.allows("https://BOOKS.local:8443/api/v1/books?limit=10"));
        for (String url : new String[] {"https://books.local", "https://books.local.evil:8443",
                "https://evil@books.local:8443", "http://books.local:8443", "intent://books.local:8443",
                "file:///data", "content://books", "data:text/html,test", "about:blank",
                "https://books.local:8443@evil", "https://x.books.local:8443"}) {
            assertFalse(url, server.allows(url));
        }
    }

    private String parse(String response) throws IOException {
        return LibraryServer.readIdentity(new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8)));
    }

    @Test public void validatesIdentityBeforeOpeningReader() throws IOException {
        assertEquals(ID, parse(RESPONSE));
        for (String body : new String[] {"<html>", "{}", RESPONSE.replace(ID, "1-1-1-1-1"),
                RESPONSE.replace("bookorbit", "unknown"), RESPONSE.replace(":1,", ":2,"),
                RESPONSE.replace(":1,", ":\"1\","), RESPONSE + " ".repeat(4096)}) {
            assertThrows(IOException.class, () -> parse(body));
        }
    }
}
