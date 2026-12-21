/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.cabinet;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.page.ResponsePage;
import com.eshabakhov.surok.school.building.cabinet.filter.FiltersConditionalCabinet;
import com.eshabakhov.surok.school.building.cabinet.input.MediaCabinetInput;
import com.eshabakhov.surok.school.building.cabinet.sort.SortsJooqCabinet;
import com.eshabakhov.surok.sql.ClasspathSql;
import lombok.EqualsAndHashCode;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.impl.DSL;

/**
 * Postgres implementation of {@link Cabinets}.
 *
 * @since 0.0.1
 * @checkstyle LambdaBodyLengthCheck (1000 lines)
 */
@EqualsAndHashCode
public final class CabinetsPostgres implements Cabinets {

    /** JOOQ DSL context for executing database queries. */
    private final DSLContext ctx;

    /** Building id. */
    private final Long bid;

    /**
     * New cabinets collection.
     *
     * @param ctx Database context
     * @param bid Building ID
     * @since 0.0.1
     */
    public CabinetsPostgres(final DSLContext ctx, final Long bid) {
        this.ctx = ctx;
        this.bid = bid;
    }

    @Override
    public Cabinet create(final CabinetInput input) throws Exception {
        final String name = input.print(new MediaCabinetInput()).print().get("name");
        return this.ctx.transactionResult(
            config -> {
                final DSLContext ttx = DSL.using(config);
                if (ttx.resultQuery(
                    new ClasspathSql("cabinet/find-existing.sql").text(),
                    this.bid,
                    name,
                    false
                ).fetchOne() == null) {
                    final Record created = ttx.resultQuery(
                        new ClasspathSql("cabinet/create.sql").text(),
                        this.bid,
                        name,
                        false
                    ).fetchOne();
                    if (created == null) {
                        throw new CabinetFailedCreateException();
                    }
                    return new CabinetPostgres(this.ctx, created.get("id", Long.class));
                } else {
                    throw new CabinetAlreadyExistsException(
                        String.format("Cabinet `%s` already exists", name)
                    );
                }
            }
        );
    }

    @Override
    public Cabinet cabinet(final long cid) throws Exception {
        final Record selected = this.ctx.resultQuery(
            new ClasspathSql("cabinet/find-by-id-and-building-id.sql").text(),
            cid,
            this.bid,
            false
        ).fetchOne();
        if (selected == null) {
            throw new CabinetNotFoundException(
                String.format("Cabinet with id=%d not found", cid)
            );
        }
        return new CabinetPostgres(this.ctx, selected.get("id", Long.class));
    }

    @Override
    public Cabinets selection(
        final Filters filters,
        final Page page,
        final Sorts sorts
    ) throws Exception {
        final Condition scoped = new FiltersConditionalCabinet(filters).condition().and(
            DSL.condition(
                new ClasspathSql("cabinet/conditions/by-building-id-and-is-deleted.sql").text(),
                this.bid,
                false
            )
        );
        return new CabinetsSelected(
            this,
            this.ctx.resultQuery(
                new ClasspathSql("cabinet/list.sql").text(),
                scoped,
                DSL.list(new SortsJooqCabinet(sorts).fields()),
                DSL.val(page.limit()),
                DSL.val((page.offset() - 1) * page.limit())
            ).fetch(selected -> new CabinetPostgres(this.ctx, selected.get("id", Long.class))),
            new ResponsePage(
                page,
                this.ctx.resultQuery(
                    new ClasspathSql("cabinet/count.sql").text(), scoped
                ).fetchSingle(0, Integer.class)
            )
        );
    }

    @Override
    public Iterable<Cabinet> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("cabinet/list-active.sql").text(), this.bid, false
        ).fetch(selected -> new CabinetPostgres(this.ctx, selected.get("id", Long.class)));
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("cabinet", this.iterate());
    }

    @Override
    public void remove(final long cid) throws Exception {
        if (this.ctx.resultQuery(
            new ClasspathSql("cabinet/find-by-id-and-building-id.sql").text(),
            cid,
            this.bid,
            false
        ).fetchOne() == null) {
            throw new CabinetNotFoundException(
                String.format("Cabinet with id=%d not found", cid)
            );
        }
        this.ctx.resultQuery(
            new ClasspathSql("cabinet/soft-delete.sql").text(), true, cid
        ).execute();
    }
}
