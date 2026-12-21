/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Operation lookup combines HTTP paths and internal declarations.
 * For example, duplicate identifiers are rejected across both sources.
 *
 * @since 0.0.1
 */
final class OperationsCatalogTest {

    /** All default consumers share the catalog created at startup. */
    @Test
    void sharesPackagedOperationDefinitions() {
        MatcherAssert.assertThat(
            "Default catalogs rebuilt the packaged operation definitions",
            new OpenApiYaml().operations(), Matchers.sameInstance(new OpenApiYaml().operations())
        );
    }

    /**
     * Both lookup forms reuse the same operation from a single-use YAML stream.
     *
     * @throws Exception If the description cannot be read
     */
    @Test
    void reusesDefinitionsFromASingleRead() throws Exception {
        final OpenApi api = new OpenApiYaml(
            new InputStreamResource(
                new ByteArrayInputStream(
                    """
                    paths:
                        /школы:
                            post: {operationId: Schools.create, x-roles: [ADMIN]}
                    """.getBytes(StandardCharsets.UTF_8)
                )
            )
        );
        MatcherAssert.assertThat(
            "The route and identifier resolved different operation definitions",
            api.operations().operation("/школы", RequestMethod.POST),
            Matchers.sameInstance(api.operations().operation("Schools.create"))
        );
    }

    /** Rejects duplicate identifiers before a domain operation can resolve the wrong rule. */
    @Test
    void rejectsDuplicateOperationIdentifiers() {
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new OpenApiYaml(
                new ByteArrayResource(
                    """
                    paths:
                        /школы/{school}/корпуса:
                            get:
                                operationId: Buildings.create
                                x-roles: [STUDENT]
                            post:
                                operationId: Buildings.create
                                x-roles: [ADMIN]
                    """.getBytes(StandardCharsets.UTF_8)
                )
            ).operations().iterate(),
            "A duplicate identifier entered the operation catalog"
        );
    }

    /**
     * Finds internal operations without adding them to HTTP paths.
     *
     * @throws Exception If the document cannot be read
     */
    @Test
    void resolvesInternalOperationsByIdentifier() throws Exception {
        MatcherAssert.assertThat(
            "An internal operation disappeared from the catalog",
            new OpenApiYaml(
                new ByteArrayResource(
                    """
                    paths: {}
                    x-operations:
                        - {operationId: Users.add, x-roles: [ADMIN]}
                    """.getBytes(StandardCharsets.UTF_8)
                )
            ).operations().operation("Users.add").identifier(),
            Matchers.is("Users.add")
        );
    }

    /** Rejects a collision between HTTP and internal operations. */
    @Test
    void rejectsIdentifiersSharedWithInternalOperations() {
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new OpenApiYaml(
                new ByteArrayResource(
                    """
                    paths:
                        /пользователи:
                            post: {operationId: Users.add, x-roles: [ADMIN]}
                    x-operations:
                        - {operationId: Users.add, x-roles: [ADMIN]}
                    """.getBytes(StandardCharsets.UTF_8)
                )
            ).operations().iterate(),
            "The catalog accepted an ambiguous identifier across its sources"
        );
    }
}
