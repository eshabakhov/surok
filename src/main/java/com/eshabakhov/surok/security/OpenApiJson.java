/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.core.util.Yaml;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * OpenAPI document encapsulating its parsed JSON representation.
 * For example, select operations without exposing or mutating the underlying tree.
 *
 * @since 0.0.1
 */
public final class OpenApiJson implements OpenApi {

    /** Pointer to security schemes within components. */
    private static final JsonPointer SCHEMES = JsonPointer.compile("/securitySchemes");

    /** Complete document, never modified by selection or serialization. */
    private final ObjectNode document;

    /** Parsed operation definitions. */
    private final Operations operations;

    /**
     * New document backed by a parsed representation.
     *
     * @param document Parsed OpenAPI document
     */
    public OpenApiJson(final ObjectNode document) {
        this(
            document, new OperationsCatalog(
                new PathsYaml(document.path("paths"), document.path("security")),
                new OperationsYaml("", document.path("x-operations"), document.path("security"))
            )
        );
    }

    /**
     * New document with its corresponding operation definitions.
     *
     * @param document Parsed OpenAPI document
     * @param catalog Operations in this document
     */
    private OpenApiJson(final ObjectNode document, final Operations catalog) {
        this.document = document;
        this.operations = catalog;
    }

    @Override
    public Paths paths() {
        return new PathsYaml(this.document.path("paths"), this.document.path("security"));
    }

    @Override
    public Operations operations() {
        return this.operations;
    }

    @Override
    public OpenApi selection(final Predicate<Operation> condition) {
        final ObjectNode selected = this.document.deepCopy();
        final ObjectNode paths = selected.withObjectProperty("paths");
        final List<Operation> visible = new ArrayList<>(paths.size());
        for (final Operation operation : this.operations().iterate()) {
            if (condition.test(operation)) {
                visible.add(operation);
            } else if (operation.path().isEmpty()) {
                selected.withArray("x-operations").removeIf(
                    item -> operation.identifier().equals(item.path("operationId").asText())
                );
            } else {
                paths.withObjectProperty(operation.path()).remove(
                    operation.method().name().toLowerCase(Locale.ROOT)
                );
            }
        }
        paths.properties().removeIf(
            entry -> entry.getKey().startsWith("/")
                && Arrays.stream(RequestMethod.values()).noneMatch(
                    method -> entry.getValue().has(method.name().toLowerCase(Locale.ROOT))
                )
        );
        return new OpenApiJson(OpenApiJson.components(selected), new OperationsCatalog(visible));
    }

    @Override
    public OpenApi relative(final String path) {
        final ObjectNode selected = this.document.deepCopy();
        if (!path.isEmpty() && "/".equals(selected.at("/servers/0/url").asText())) {
            selected.withObject("/servers/0").put("url", path);
        }
        return new OpenApiJson(selected, this.operations);
    }

    @Override
    public byte[] json() throws IOException {
        return Json.mapper().writeValueAsBytes(this.document);
    }

    @Override
    public byte[] yaml() throws IOException {
        return Yaml.mapper().writeValueAsBytes(this.document);
    }

    /*
     * Retain transitive component dependencies of the selected document.
     */
    private static ObjectNode components(final ObjectNode source) {
        final JsonNode catalog = source.path("components");
        source.remove("components");
        final ObjectNode selected = source.objectNode();
        final Deque<JsonPointer> pending = new ArrayDeque<>(
            OpenApiJson.references(source).toList()
        );
        while (!pending.isEmpty()) {
            final JsonPointer reference = pending.removeFirst();
            if (selected.at(reference).isMissingNode()) {
                final JsonNode component = catalog.at(reference);
                if (!component.isMissingNode()) {
                    selected.withObjectProperty(reference.getMatchingProperty())
                        .set(reference.tail().getMatchingProperty(), component);
                    OpenApiJson.references(component).forEach(pending::addLast);
                }
            }
        }
        if (!selected.isEmpty()) {
            source.set("components", selected);
        }
        return source;
    }

    /*
     * Follow local references and the named schemes of security requirements.
     */
    private static Stream<JsonPointer> references(final JsonNode node) {
        return Stream.concat(
            node.findValuesAsText("$ref").stream()
                .filter(ref -> ref.startsWith("#/components/"))
                .map(ref -> JsonPointer.compile(URI.create(ref).getFragment()).tail())
                .filter(ref -> !ref.tail().matches()).map(
                    ref -> JsonPointer.empty().appendProperty(ref.getMatchingProperty())
                        .appendProperty(ref.tail().getMatchingProperty())
                ),
            node.findValues("security").stream().filter(JsonNode::isArray)
                .flatMap(array -> StreamSupport.stream(array.spliterator(), false))
                .filter(JsonNode::isObject)
                .flatMap(requirement -> requirement.properties().stream())
                .map(Map.Entry::getKey)
                .map(OpenApiJson.SCHEMES::appendProperty)
        ).distinct();
    }
}
