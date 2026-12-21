/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.Media;

/**
 * Operations supplied by an existing iterable without an OpenAPI document.
 * For example, an empty collection represents an actor with no declared operations.
 *
 * @since 0.0.1
 */
public final class OperationsFake implements Operations {

    /** Supplied operations. */
    private final Iterable<Operation> items;

    /**
     * New supplied operations.
     *
     * @param items Represented operations
     */
    public OperationsFake(final Iterable<Operation> items) {
        this.items = items;
    }

    @Override
    public Iterable<Operation> iterate() {
        return this.items;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("operation", this.iterate());
    }
}
