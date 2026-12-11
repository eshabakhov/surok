/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

/**
 * Filter parameter.
 *
 * @since 0.0.1
 */
public interface Filter extends Printable {

    /**
     * Filter field name.
     *
     * @return Field name
     */
    String name();

    /**
     * Filter value.
     *
     * @return Value
     */
    String value();
}
