/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.sort;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Sort;
import com.eshabakhov.surok.Sorts;
import java.util.List;
import lombok.EqualsAndHashCode;

/**
 * Request sorting parameters.
 *
 * @since 0.0.1
 */
@EqualsAndHashCode
public final class SortsRequest implements Sorts {

    /**
     * Sorting parameters.
     */
    private final List<Sort> origin;

    /**
     * Ctor.
     *
     * @param origin Sorting parameters
     * @since 0.0.1
     */
    public SortsRequest(final List<Sort> origin) {
        this.origin = origin;
    }

    @Override
    public List<Sort> sorts() {
        return this.origin;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("sort", this.origin.stream().map(StWeb::new).toList());
    }
}
