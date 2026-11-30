package com.clauselens.document;

import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.util.Set;

/**
 * SAX handler for Tika's XHTML output that turns block-level elements into paragraph breaks
 * instead of dropping the structure. Keeps DOCX paragraph boundaries when extracting text.
 */
class BlockTextContentHandler extends DefaultHandler {

    private static final Set<String> BLOCK_ELEMENTS = Set.of(
            "p", "div", "h1", "h2", "h3", "h4", "h5", "h6",
            "li", "ul", "ol", "table", "tr", "td", "th", "blockquote", "pre");

    private final StringBuilder text = new StringBuilder();
    private boolean pendingBreak;

    @Override
    public void characters(char[] ch, int start, int length) {
        if (length == 0) {
            return;
        }
        if (pendingBreak) {
            text.append('\n');
            pendingBreak = false;
        }
        text.append(ch, start, length);
    }

    @Override
    public void ignorableWhitespace(char[] ch, int start, int length) {
        characters(ch, start, length);
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes) {
        if ("br".equals(elementName(localName, qName))) {
            pendingBreak = true;
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
        if (BLOCK_ELEMENTS.contains(elementName(localName, qName))) {
            pendingBreak = true;
        }
    }

    String text() {
        return text.toString();
    }

    private String elementName(String localName, String qName) {
        String name = localName == null || localName.isBlank() ? qName : localName;
        if (name == null) {
            return "";
        }
        int colon = name.indexOf(':');
        return (colon >= 0 ? name.substring(colon + 1) : name).toLowerCase(java.util.Locale.ROOT);
    }
}
