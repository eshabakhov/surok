/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.Media;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * A flat operation index over HTTP paths and internal declarations.
 * For example, domain authorization resolves either kind by its unique operationId.
 *
 * @since 0.0.1
 */
public final class OperationsCatalog implements Operations {

    /** Operations indexed in declaration order. */
    private final Map<String, Operation> definitions;

    /**
     * New operation index.
     *
     * @param paths HTTP path collection
     * @param extensions Internal declarations
     */
    public OperationsCatalog(final Paths paths, final Operations extensions) {
        this(
            Stream.concat(
                StreamSupport.stream(paths.iterate().spliterator(), false).flatMap(
                    path -> StreamSupport.stream(path.operations().iterate().spliterator(), false)
                ),
                StreamSupport.stream(extensions.iterate().spliterator(), false)
            ).toList()
        );
    }

    /**
     * Index already parsed operations.
     *
     * @param declarations Operation definitions in declaration order
     */
    OperationsCatalog(final Iterable<Operation> declarations) {
        this(OperationsCatalog.index(declarations));
    }

    /**
     * New catalog backed by an immutable ordered index.
     *
     * @param operations Indexed declarations
     */
    private OperationsCatalog(final Map<String, Operation> operations) {
        this.definitions = operations;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("operation", this.iterate());
    }

    @Override
    public Iterable<Operation> iterate() {
        return this.definitions.values();
    }

    @Override
    public Operation operation(final String identifier) {
        final Operation operation = this.definitions.get(identifier);
        if (operation == null) {
            throw new IllegalArgumentException(
                String.format("Unknown API operation: %s", identifier)
            );
        }
        return operation;
    }

    @Override
    public Operation operation(final String path, final RequestMethod method) {
        if (!path.startsWith("/")) {
            throw new IllegalArgumentException(String.format("Unknown API path: %s", path));
        }
        return Operations.super.operation(path, method);
    }

    private static Map<String, Operation> index(final Iterable<Operation> declarations) {
        final Map<String, Operation> operations = new LinkedHashMap<>();
        for (final Operation operation : declarations) {
            if (operations.putIfAbsent(operation.identifier(), operation) != null) {
                throw new IllegalArgumentException(
                    String.format("Duplicate API operation: %s", operation.identifier())
                );
            }
        }
        return Collections.unmodifiableMap(operations);
    }
}
