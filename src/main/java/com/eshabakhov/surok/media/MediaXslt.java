/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;

/**
 * HTML media produced by an XML document and an XSLT transformation.
 *
 * @since 0.0.1
 */
public final class MediaXslt implements Media<String> {

    /** XML media. */
    private final Media<String> xml;

    /** XSLT transformation. */
    private final Xslt xslt;

    /**
     * New XSLT media.
     *
     * @param xml XML media
     * @param xslt XSLT transformation
     */
    public MediaXslt(final Media<String> xml, final Xslt xslt) {
        this.xml = xml;
        this.xslt = xslt;
    }

    @Override
    public MediaXslt attribute(final String name, final String value) {
        return new MediaXslt(this.xml.attribute(name, value), this.xslt);
    }

    @Override
    public MediaXslt attribute(final String name, final Long value) {
        return new MediaXslt(this.xml.attribute(name, value), this.xslt);
    }

    @Override
    public MediaXslt attribute(final String name, final Integer value) {
        return new MediaXslt(this.xml.attribute(name, value), this.xslt);
    }

    @Override
    public MediaXslt attribute(final String name, final Boolean value) {
        return new MediaXslt(this.xml.attribute(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final String name, final String value) {
        return new MediaXslt(this.xml.with(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final String name, final Long value) {
        return new MediaXslt(this.xml.with(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final String name, final Integer value) {
        return new MediaXslt(this.xml.with(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final String name, final Boolean value) {
        return new MediaXslt(this.xml.with(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final String name, final Printable value)
        throws Exception {
        return new MediaXslt(this.xml.with(name, value), this.xslt);
    }

    @Override
    public MediaXslt with(final Printable value) throws Exception {
        return new MediaXslt(this.xml.with(value), this.xslt);
    }

    @Override
    public MediaXslt include(final String... names) {
        return new MediaXslt(this.xml.include(names), this.xslt);
    }

    @Override
    public String print() {
        return this.xslt.transform(this.xml.print());
    }
}
