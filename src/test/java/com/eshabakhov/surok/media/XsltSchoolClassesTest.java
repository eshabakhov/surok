/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * School class XSLT views preserve form values and safe navigation.
 *
 * @since 0.0.1
 */
final class XsltSchoolClassesTest {

    /** Verifies the native creation form submits a hidden CSRF token. */
    @Test
    void printsTheProtectedCreationForm() {
        MatcherAssert.assertThat(
            "The class creation form lost its hidden CSRF field or form assets",
            XsltSchoolClassesTest.page("create"),
            Matchers.allOf(
                Matchers.containsString("name=\"_csrf\" type=\"hidden\" value=\"token\""),
                Matchers.containsString("id=\"grade-name\" name=\"grade\" type=\"number\""),
                Matchers.containsString("id=\"litera-name\" name=\"litera\""),
                Matchers.containsString("Укажите параллель от 1 до 11 и непустую литеру"),
                Matchers.containsString("href=\"/css/school/school-classes.css\""),
                Matchers.containsString("src=\"/js/school/school-classes.js\""),
                Matchers.not(Matchers.containsString("style=\""))
            )
        );
    }

    @Test
    void leavesCreationFieldsEmpty() {
        final String page = XsltSchoolClassesTest.page("create");
        MatcherAssert.assertThat(
            page.substring(page.indexOf("<main")),
            Matchers.allOf(
                Matchers.containsString("action=\"/schools/3/classes\""),
                Matchers.containsString("value=\"\""),
                Matchers.containsString("placeholder=\"Например: 10\""),
                Matchers.not(Matchers.containsString("value=\"5\"")),
                Matchers.not(Matchers.containsString("value=\"А\""))
            )
        );
    }

    @Test
    void printsBothEditingValues() {
        MatcherAssert.assertThat(
            "The class edit page lost its values, canonical action or CSRF metadata",
            XsltSchoolClassesTest.page("edit"),
            Matchers.allOf(
                Matchers.containsString("action=\"/schools/3/classes/7\""),
                Matchers.containsString("id=\"school-class-edit-form\""),
                Matchers.containsString("src=\"/js/school/school-class-edit.js\""),
                Matchers.containsString("<meta name=\"_csrf\" content=\"token\""),
                Matchers.containsString("<meta name=\"_csrf_header\" content=\"X-XSRF-TOKEN\""),
                Matchers.containsString("value=\"5\""),
                Matchers.containsString("value=\"А\""),
                Matchers.containsString("Сохранить"),
                Matchers.not(Matchers.containsString("placeholder=\"Например:"))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"list", "create", "edit", "details"})
    void keepsSchoolNavigation(final String view) {
        final String page = XsltSchoolClassesTest.page(view);
        MatcherAssert.assertThat(
            page.substring(page.indexOf("<aside"), page.indexOf("</aside>")),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools/3/schedules/9\""),
                Matchers.containsString("Учебный год"),
                Matchers.containsString("href=\"/schools/3/classes\""),
                Matchers.containsString("href=\"/schools/3/buildings\""),
                Matchers.not(Matchers.containsString("/buildings/7"))
            )
        );
    }

    @Test
    void printsDetailsAndCanonicalRemoval() {
        MatcherAssert.assertThat(
            XsltSchoolClassesTest.page("details"),
            Matchers.allOf(
                Matchers.containsString("Параллель:"),
                Matchers.containsString("Литера:"),
                Matchers.containsString("data-uri=\"/schools/3/classes/7\""),
                Matchers.containsString("data-redirect=\"/schools/3/classes\""),
                Matchers.containsString("href=\"/schools/3/classes/7/edit\""),
                Matchers.not(Matchers.containsString("/api/"))
            )
        );
    }

    @ParameterizedTest
    @CsvSource({"ASC, &uarr;", "DESC, &darr;", "NONE, ↕"})
    void printsSortingAndPagination(final String direction, final String icon) {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/school-classes.xsl", "list-fragment").transform(
                XsltSchoolClassesTest.document("list-fragment").replace(
                    "<direction>NONE", String.format("<direction>%s", direction)
                )
            ),
            Matchers.allOf(
                Matchers.containsString("data-sort=\"name\""),
                Matchers.containsString(icon),
                Matchers.containsString("id=\"school-classes-results\""),
                Matchers.containsString("id=\"school-classes-pagination\""),
                Matchers.containsString("data-limit=\"30\""),
                Matchers.containsString("class=\"pagination-btn pagination-next\""),
                Matchers.not(Matchers.containsString("<html"))
            )
        );
    }

    @Test
    void escapesClassNames() {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/school-classes.xsl", "list-fragment").transform(
                XsltSchoolClassesTest.document(
                    "list-fragment"
                ).replace("5А", "5&lt;script&gt;")
            ),
            Matchers.allOf(
                Matchers.containsString("5&lt;script&gt;"),
                Matchers.not(Matchers.containsString("title=\"Открыть\">5<script>")),
                Matchers.containsString("href=\"/schools/3/classes/7\""),
                Matchers.not(Matchers.containsString("/api/"))
            )
        );
    }

    private static String page(final String view) {
        return new XsltClasspath("xslt/school-classes.xsl", view)
            .transform(XsltSchoolClassesTest.document(view));
    }

    private static String document(final String view) {
        return String.format(
            """
            <surok>%s
                <school id="3"><name>Школа</name></school><navigation><schedule id="9"
                    ><name>Учебный год</name>
                </schedule></navigation>
                <error>true</error><csrf><parameter>_csrf</parameter><token>token</token>
                    <header>X-XSRF-TOKEN</header></csrf>
                <classes offset="1" limit="15" total="60"
                    totalPages="4" hasNext="true" hasPrev="false"><schoolClass id="7"
                    ><grade>5</grade><name>5А</name><litera>А</litera>
                </schoolClass></classes><sorts><sort><name>name</name><direction>NONE</direction>
                </sort></sorts>
            </surok>
            """, switch (view) {
                case "create" -> "<schoolClass><grade></grade><name/><litera/></schoolClass>";
                case "edit", "details" ->
                    """
                    <schoolClass id="7"><grade>5</grade><name>5А</name>
                    <litera>А</litera></schoolClass>
                    """;
                case null, default -> "";
            }
        );
    }
}
