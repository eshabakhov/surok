/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import java.util.ArrayList;
import java.util.List;

/**
 * Federal curriculums offered for load planning with their requirements.
 * For example, printing this collection lets a school inspect every offered plan.
 *
 * @since 0.0.1
 */
public final class CurriculumsOffered implements Curriculums {

    /**
     * Complete collection.
     */
    private final Curriculums origin;

    /**
     * New offered curriculums.
     *
     * @param origin Available curriculums
     */
    public CurriculumsOffered(final Curriculums origin) {
        this.origin = origin;
    }

    @Override
    public Curriculum create(final CurriculumInput input) throws Exception {
        return this.origin.create(input);
    }

    @Override
    public Curriculum curriculum(final long id) throws Exception {
        final Curriculum curriculum = this.origin.curriculum(id);
        return new CurriculumWithRequirements(curriculum, curriculum.requirements());
    }

    @Override
    public Curriculums selection(
        final Filters filters,
        final Page requested,
        final Sorts sorts
    ) throws Exception {
        return this.origin.selection(filters, requested, sorts);
    }

    @Override
    public Iterable<Curriculum> iterate() {
        final List<Curriculum> offers = new ArrayList<>(0);
        for (final Curriculum curriculum : this.origin.iterate()) {
            offers.add(new CurriculumWithRequirements(curriculum, curriculum.requirements()));
        }
        return offers;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("curriculum", this.iterate());
    }

    @Override
    public void remove(final long id) throws Exception {
        this.origin.remove(id);
    }
}
