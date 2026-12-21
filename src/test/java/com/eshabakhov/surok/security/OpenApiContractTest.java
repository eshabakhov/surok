/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Verifies coverage of the published OpenAPI contract.
 * For example, each documented media type must have a schema and a sample body.
 *
 * @since 0.0.1
 */
final class OpenApiContractTest {

    /**
     * Keeps resource metadata consistent with XML printing.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void describesResourceMetadataAsXmlAttributes() throws Exception {
        MatcherAssert.assertThat(
            "The response schemas describe resource metadata as XML elements",
            Json.mapper().readTree(new OpenApiYaml().json())
                .path("components").path("schemas").properties().stream()
                .filter(schema -> schema.getValue().has("xml")).flatMap(
                    schema -> schema.getValue().path("properties").properties().stream()
                ).filter(
                    field -> Set.of(
                        "id", "uid", "code", "limit", "offset", "total", "totalPages",
                        "hasNext", "hasPrev"
                    ).contains(field.getKey())
                ).filter(field -> !field.getValue().path("xml").path("attribute").asBoolean())
                .map(Map.Entry::getKey).toList(),
            Matchers.empty()
        );
    }

    /**
     * Shares one schema between equivalent JSON and XML media types.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void sharesSchemasBetweenJsonAndXmlRepresentations() throws Exception {
        MatcherAssert.assertThat(
            "Equivalent JSON and XML representations reference different schemas",
            Json.mapper().readTree(new OpenApiYaml().json()).findValues("content").stream().flatMap(
                content -> content.properties().stream().filter(
                    media -> media.getKey().endsWith("json")
                        && content.has(media.getKey().replaceFirst("json$", "xml"))
                ).filter(
                    media -> !media.getValue().path("schema").equals(
                        content.path(media.getKey().replaceFirst("json$", "xml"))
                            .path("schema")
                    )
                ).map(Map.Entry::getKey)
            ).toList(),
            Matchers.empty()
        );
    }

    /**
     * Avoids format-specific copies of existing resource schemas.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void omitsFormatSpecificSchemaDuplicates() throws Exception {
        final JsonNode schemas = Json.mapper().readTree(new OpenApiYaml().json())
            .path("components").path("schemas");
        MatcherAssert.assertThat(
            "The contract duplicates resource schemas for individual response formats",
            schemas.properties().stream().map(Map.Entry::getKey)
                .filter(name -> name.endsWith("Xml") || name.endsWith("Json"))
                .filter(name -> schemas.has(name.replaceFirst("(Xml|Json)$", ""))).toList(),
            Matchers.empty()
        );
    }

    /**
     * Describes domain XML children without changing the JSON collection property.
     *
     * @param name Shared schema name
     * @param root XML collection name
     * @param element XML entry name
     * @throws Exception If the specification cannot be read
     */
    @ParameterizedTest
    @CsvSource({
        "SchoolList, schools, school",
        "BuildingList, buildings, building",
        "CabinetList, cabinets, cabinet",
        "ScheduleList, schedules, schedule",
        "SchoolClassList, classes, schoolClass",
        "SubjectList, subjects, subject",
        "CurriculumList, curriculums, curriculum",
        "RequirementList, requirements, requirement",
        "ClassLoadList, loads, load",
        "SchoolMemberList, users, user"
    })
    void describesCollectionsWithDomainXmlElements(
        final String name, final String root, final String element
    ) throws Exception {
        final JsonNode schema = Json.mapper().readTree(new OpenApiYaml().json())
            .path("components").path("schemas").path(name);
        MatcherAssert.assertThat(
            "The shared collection schema changed the JSON property or XML element structure",
            List.of(
                schema.at("/xml/name").asText(),
                schema.at("/properties/items/type").asText(),
                schema.at("/properties/items/items/xml/name").asText(),
                schema.at("/properties/items/xml/wrapped").asBoolean(true)
            ),
            Matchers.contains(root, "array", element, false)
        );
    }

    /**
     * Keeps meaningful domain values in XML elements.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void describesDomainValuesAsXmlElements() throws Exception {
        MatcherAssert.assertThat(
            "The response schemas describe domain values as XML attributes",
            Json.mapper().readTree(new OpenApiYaml().json())
                .path("components").path("schemas").properties().stream()
                .filter(schema -> schema.getValue().has("xml")).flatMap(
                    schema -> schema.getValue().path("properties").properties().stream()
                ).filter(
                    field -> Set.of("grade", "origin", "partType", "decision")
                        .contains(field.getKey())
                ).filter(field -> field.getValue().path("xml").path("attribute").asBoolean())
                .map(Map.Entry::getKey).toList(),
            Matchers.empty()
        );
    }

    /**
     * Requires a typed example for every request and response representation.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void describesEveryDocumentedRepresentation() throws Exception {
        final JsonNode document = Json.mapper().readTree(new OpenApiYaml().json());
        MatcherAssert.assertThat(
            "The API contract has representations without schemas or examples",
            document.path("paths").properties().stream().flatMap(
                path -> path.getValue().properties().stream().flatMap(
                    operation -> this.representations(document, path.getKey(), operation)
                )
            ).toList(),
            Matchers.empty()
        );
    }

    /**
     * Requires descriptions and explicit types for named payload fields.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void documentsTheFieldsOfEveryObjectSchema() throws Exception {
        MatcherAssert.assertThat(
            "An OpenAPI object or field lacks a description or type",
            Json.mapper().readTree(new OpenApiYaml().json())
                .path("components").path("schemas").properties().stream()
                .flatMap(this::fields).toList(),
            Matchers.empty()
        );
    }

    /**
     * Keeps reusable examples and schemas available in the packaged document.
     *
     * @throws Exception If the specification cannot be read
     */
    @Test
    void resolvesEveryReusableExampleAndSchema() throws Exception {
        final JsonNode document = Json.mapper().readTree(new OpenApiYaml().json());
        MatcherAssert.assertThat(
            "The API contract has references that cannot be resolved",
            document.findValuesAsText("$ref").stream().filter(
                ref -> !ref.startsWith("#/") || document.at(ref.substring(1)).isMissingNode()
            ).toList(),
            Matchers.empty()
        );
    }

    /*
     * Check request and response bodies for the operation.
     */
    private Stream<String> representations(
        final JsonNode document, final String path, final Map.Entry<String, JsonNode> operation
    ) {
        final String route = String.format("%s %s", operation.getKey(), path);
        return Stream.concat(
            this.media(document, operation.getValue().path("requestBody"), route),
            operation.getValue().path("responses").properties().stream().flatMap(
                response -> this.media(
                    document, response.getValue(), String.format("%s %s", route, response.getKey())
                )
            )
        );
    }

    /*
     * Resolve a reusable body and find representations with incomplete documentation.
     */
    private Stream<String> media(final JsonNode document, final JsonNode body, final String route) {
        final JsonNode value;
        if (body.has("$ref")) {
            value = document.at(body.path("$ref").asText().substring(1));
        } else {
            value = body;
        }
        return value.path("content").properties().stream().filter(
            media -> !media.getValue().has("schema") || !media.getValue().has("example")
                && media.getValue().path("examples").isEmpty()
        ).map(media -> String.format("%s %s", route, media.getKey()));
    }

    /*
     * Find object schemas and properties with incomplete documentation.
     */
    private Stream<String> fields(final Map.Entry<String, JsonNode> schema) {
        final JsonNode value = schema.getValue();
        return Stream.concat(
            Stream.of(schema.getKey()).filter(
                name -> value.path("description").asText().isBlank()
                    || "object".equals(value.path("type").asText())
                    && value.path("properties").isEmpty()
            ),
            value.path("properties").properties().stream().filter(
                field -> field.getValue().path("description").asText().isBlank()
                    || !field.getValue().has("type") && !field.getValue().has("allOf")
                    && !field.getValue().has("oneOf")
            ).map(field -> String.format("%s.%s", schema.getKey(), field.getKey()))
        );
    }
}
