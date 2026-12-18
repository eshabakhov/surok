/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UrAcAuth;
import com.eshabakhov.surok.user.UrAcPostgres;
import java.io.IOException;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Resolve a controller's actor with the running application's dependencies.
 *
 * @since 0.0.1
 */
@Component
public final class RequestActor {

    /** Database for current account state. */
    private final DSLContext database;

    /** Packaged permission catalog. */
    private final Operations catalog;

    /**
     * New resolver.
     *
     * @param database Database
     * @throws IOException If the operation catalog cannot be loaded
     */
    @Autowired
    public RequestActor(final DSLContext database) throws IOException {
        this(database, new OaYaml().operations());
    }

    private RequestActor(final DSLContext database, final Operations catalog) {
        this.database = database;
        this.catalog = catalog;
    }

    /**
     * Resolve a signed-in identity or pass through an existing domain visitor.
     *
     * @param principal Spring principal
     * @return Current visitor
     */
    public Object resolve(final Object principal) {
        Object actor = principal;
        if (principal instanceof SessionUser user) {
            actor = new UrAcAuth(new UrAcPostgres(this.database, user.uid()), this.catalog);
        }
        return actor;
    }
}
