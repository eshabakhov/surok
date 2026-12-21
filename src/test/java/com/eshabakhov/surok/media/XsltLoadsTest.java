/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Read-only teaching load views with draft navigation.
 *
 * @since 0.0.1
 */
final class XsltLoadsTest {

    @Test
    void directsAllLoadChangesToTheDraft() {
        MatcherAssert.assertThat(
            "The load page still offered a separate manual editor",
            XsltLoadsTest.page("list"),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools/3/schedules/9/loads/draft\""),
                Matchers.not(Matchers.containsString("/loads/create")),
                Matchers.not(Matchers.containsString("/loads/7/edit")),
                Matchers.not(Matchers.containsString("load-delete")),
                Matchers.not(Matchers.containsString("<form")),
                Matchers.not(Matchers.containsString("<dialog"))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"list", "details"})
    void printsReadOnlyPagesWithExternalAssets(final String view) {
        MatcherAssert.assertThat(
            "The read-only load page lost its assets or exposed a manual editor",
            XsltLoadsTest.page(view),
            Matchers.allOf(
                Matchers.containsString("href=\"/css/school/class-loads.css\""),
                Matchers.containsString("src=\"/js/school/class-loads.js\""),
                Matchers.containsString("href=\"/schools/3/schedules/9/loads/draft\""),
                Matchers.not(Matchers.containsString("name=\"hours\"")),
                Matchers.not(Matchers.containsString("/loads/7/edit")),
                Matchers.not(Matchers.containsString("load-delete")),
                Matchers.not(Matchers.containsString("<form")),
                Matchers.not(Matchers.containsString("/api/"))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"list", "details"})
    void keepsScheduleContextInNavigation(final String view) {
        final String page = XsltLoadsTest.page(view);
        MatcherAssert.assertThat(
            page.substring(page.indexOf("<aside"), page.indexOf("</aside>")),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools/3/schedules/9\""),
                Matchers.containsString("class=\"sidebar-schedule-link active\""),
                Matchers.not(Matchers.containsString("Учебная нагрузка")),
                Matchers.containsString("Учебный год"),
                Matchers.not(Matchers.containsString("/buildings/7")),
                Matchers.not(Matchers.containsString("/classes/7")),
                Matchers.not(Matchers.containsString("/classes/10")),
                Matchers.not(Matchers.containsString("/subjects/30"))
            )
        );
    }

    @Test
    void printsEscapedFragmentWithPagination() {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/class-loads.xsl", "list-fragment").transform(
                XsltLoadsTest.document().replace("Математика", "&lt;script&gt;Математика")
            ),
            Matchers.allOf(
                Matchers.containsString("&lt;script&gt;Математика"),
                Matchers.containsString("id=\"loads-results\""),
                Matchers.containsString("id=\"loads-pagination\""),
                Matchers.containsString("data-offset=\"2\""),
                Matchers.containsString("data-limit=\"30\""),
                Matchers.not(Matchers.containsString("<html")),
                Matchers.not(Matchers.containsString("<dialog"))
            )
        );
    }

    @Test
    void showsEmptyState() {
        final String document = XsltLoadsTest.document();
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/class-loads.xsl", "list-fragment").transform(
                String.format(
                    "%s%s", document.substring(0, document.indexOf("<load ")),
                    document.substring(document.indexOf("</load>") + "</load>".length())
                )
            ),
            Matchers.containsString("Нагрузка пока не заполнена. Перейдите в автозаполнение.")
        );
    }

    private static String page(final String view) {
        return new XsltClasspath(
            "xslt/class-loads.xsl", view
        ).transform(XsltLoadsTest.document());
    }

    private static String document() {
        return """
            <surok>
                <school id="3"><name>Школа</name></school><navigation><schedule id="9"
                    ><name>Учебный год</name>
                </schedule></navigation>
                <schedule id="9"><name>Учебный год</name></schedule>
                <csrf><parameter>_csrf</parameter><token>token</token></csrf><error></error>
                <classes><schoolClass id="10"><name>5А</name></schoolClass></classes>
                <subjects><subject id="30"><name>Математика</name></subject></subjects>
                <loads offset="1" limit="15" total="30"
                    totalPages="2" hasNext="true" hasPrev="false"><load id="7"
                ><schoolClass id="10"><name>5А</name></schoolClass>
                    <subject id="30"><origin>FEDERAL</origin><name>Математика</name></subject>
                    <hours>5</hours>
                </load></loads>
            </surok>
            """;
    }
}
