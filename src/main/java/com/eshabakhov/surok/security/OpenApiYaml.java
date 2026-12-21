/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.util.Yaml;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.util.function.SingletonSupplier;

/**
 * OpenAPI description stored as a YAML resource.
 * The packaged description is shared by all default instances.
 *
 * @since 0.0.1
 */
public final class OpenApiYaml implements OpenApi {

    /** One immutable description shared by default consumers. */
    private static final Supplier<OpenApiJson> PACKAGED = SingletonSupplier.of(
        () -> {
            try {
                return OpenApiYaml.read(new ClassPathResource("openapi.yml"));
            } catch (final IOException failure) {
                throw new UncheckedIOException("Cannot load openapi.yml", failure);
            }
        }
    );

    /** Canonical description. */
    private final OpenApiJson description;

    /**
     * New description from the packaged OpenAPI resource.
     */
    public OpenApiYaml() {
        this(OpenApiYaml.PACKAGED.get());
    }

    /**
     * New description from YAML.
     *
     * @param source Canonical resource
     * @throws IOException If the YAML cannot be read
     */
    public OpenApiYaml(final Resource source) throws IOException {
        this(OpenApiYaml.read(source));
    }

    /**
     * New description backed by an immutable operation catalog.
     *
     * @param description Parsed document
     */
    private OpenApiYaml(final OpenApiJson description) {
        this.description = description;
    }

    @Override
    public Paths paths() {
        return this.description.paths();
    }

    @Override
    public Operations operations() {
        return this.description.operations();
    }

    @Override
    public OpenApi selection(final Predicate<Operation> condition) {
        return this.description.selection(condition);
    }

    @Override
    public OpenApi relative(final String path) {
        return this.description.relative(path);
    }

    @Override
    public byte[] json() throws IOException {
        return this.description.json();
    }

    @Override
    public byte[] yaml() throws IOException {
        return this.description.yaml();
    }

    /*
     * Load an independent document while closing the resource stream.
     */
    private static OpenApiJson read(final Resource source) throws IOException {
        try (InputStream stream = source.getInputStream()) {
            return new OpenApiJson(Yaml.mapper().readValue(stream, ObjectNode.class));
        }
    }
}
