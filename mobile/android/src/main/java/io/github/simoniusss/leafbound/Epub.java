package io.github.simoniusss.leafbound;

import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.zip.*;

import javax.xml.parsers.SAXParserFactory;

/** Read the package spine in publication order. Nothing is extracted or fetched. */
final class Epub {
    private final ZipFile zip;
    private int remaining = 16 << 20;

    private Epub(ZipFile zip) {
        this.zip = zip;
    }

    static List<String> read(File file) throws Exception {
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.size() > 20000) throw new IOException();
            return new Epub(zip).pages();
        }
    }

    private void parse(String path, DefaultHandler handler) throws Exception {
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) throw new IOException();
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (InputStream in = zip.getInputStream(entry)) {
            Api.copy(in, data, Math.min(remaining, 4 << 20));
        }
        remaining -= data.size();
        String xml =
                data.toString("UTF-8")
                        .replaceFirst("^\uFEFF", "")
                        .replaceFirst("<!DOCTYPE[^<>\\[]*>", "")
                        .replace("&nbsp;", "&#160;");
        if (xml.contains("<!DOCTYPE") || xml.contains("<!ENTITY")) throw new IOException();
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        XMLReader reader = factory.newSAXParser().getXMLReader();
        reader.setEntityResolver(
                (publicId, systemId) -> {
                    throw new SAXException("External entity");
                });
        reader.setContentHandler(handler);
        reader.setErrorHandler(handler);
        reader.parse(new InputSource(new StringReader(xml)));
    }

    private List<String> pages() throws Exception {
        String[] root = {null};
        parse(
                "META-INF/container.xml",
                new DefaultHandler() {
                    public void startElement(String uri, String name, String q, Attributes attrs) {
                        if (name.equals("rootfile") && root[0] == null)
                            root[0] = attrs.getValue("full-path");
                    }
                });
        if (root[0] == null) throw new IOException();
        Map<String, String> items = new HashMap<>();
        List<String> spine = new ArrayList<>();
        parse(
                root[0],
                new DefaultHandler() {
                    public void startElement(String uri, String name, String q, Attributes attrs) {
                        if (name.equals("item"))
                            items.put(attrs.getValue("id"), attrs.getValue("href"));
                        if (name.equals("itemref")) spine.add(attrs.getValue("idref"));
                    }
                });
        if (spine.size() > 3000) throw new IOException();
        URI base = new URI(null, null, "/" + root[0], null);
        List<String> pages = new ArrayList<>();
        for (String id : spine) {
            String href = items.get(id);
            if (href == null) throw new IOException();
            URI entry = base.resolve(href.replace(" ", "%20"));
            if (entry.isAbsolute()
                    || entry.getAuthority() != null
                    || entry.getPath().contains("/../")) throw new IOException();
            Chapter chapter = new Chapter();
            parse(entry.getPath().substring(1), chapter);
            String text = chapter.text.toString().trim();
            for (int start = 0; start < text.length(); ) {
                int end = Math.min(start + 1400, text.length());
                if (end < text.length()) {
                    int split = Math.max(text.lastIndexOf(' ', end), text.lastIndexOf('\n', end));
                    if (split > start + 1000) end = split;
                    if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
                }
                pages.add(text.substring(start, end).trim());
                start = end;
            }
        }
        if (pages.isEmpty()) throw new IOException();
        return pages;
    }

    private static final class Chapter extends DefaultHandler {
        final StringBuilder text = new StringBuilder();
        int skip;
        boolean space;

        public void startElement(String uri, String name, String q, Attributes attrs) {
            if (skip > 0
                    || name.equals("head")
                    || name.equals("style")
                    || name.equals("script")
                    || name.equals("svg")) skip++;
        }

        public void characters(char[] chars, int start, int count) {
            if (skip > 0) return;
            for (int i = start; i < start + count; i++) {
                char c = chars[i];
                if (Character.isWhitespace(c)) space = true;
                else {
                    if (space && text.length() > 0 && text.charAt(text.length() - 1) != '\n')
                        text.append(' ');
                    space = false;
                    text.append(c);
                }
            }
        }

        public void endElement(String uri, String name, String q) {
            if (skip > 0) {
                skip--;
                return;
            }
            switch (name) {
                case "br":
                case "li":
                case "p":
                case "div":
                case "blockquote":
                case "h1":
                case "h2":
                case "h3":
                case "h4":
                case "h5":
                case "h6":
                    if (text.length() > 0 && text.charAt(text.length() - 1) != '\n')
                        text.append("\n\n");
            }
        }
    }
}
