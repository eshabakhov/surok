/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Profile XSLT views preserve navigation, forms and display states.
 *
 * @since 0.0.1
 */
final class XsltAccountTest {

    @Test
    void printsProfileFieldsAndLogout() {
        MatcherAssert.assertThat(
            new XsltClasspath(
                "xslt/profile.xsl", "profile"
            ).transform(XsltAccountTest.profile()),
            Matchers.allOf(
                Matchers.containsString("Соколова"),
                Matchers.containsString("TEACHER"),
                Matchers.containsString("href=\"/schools/3/schedules/9\""),
                Matchers.containsString("href=\"/schools/3/subjects\""),
                Matchers.containsString("action=\"/logout\""),
                Matchers.containsString("name=\"_csrf\" type=\"hidden\" value=\"token\""),
                Matchers.containsString("href=\"/css/user/profile.css\""),
                Matchers.not(Matchers.containsString("/users/subscription")),
                Matchers.not(Matchers.containsString("style=\"")),
                Matchers.not(Matchers.containsString("<svg:"))
            )
        );
    }

    @Test
    void omitsSchoolNavigationWhenAccountHasNoSchool() {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/profile.xsl", "profile").transform(
                """
                <surok><user id="1"><username>Admin</username><admin>true</admin></user>
                    <initial>A</initial><roles></roles></surok>
                """
            ),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools\""),
                Matchers.containsString("href=\"/federal/curriculums\""),
                Matchers.containsString("Нет ролей"),
                Matchers.not(Matchers.containsString("/schools//")),
                Matchers.not(Matchers.containsString("title=\"Расписания\""))
            )
        );
    }

    @Test
    void escapesProfileNames() {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/profile.xsl", "profile").transform(
                XsltAccountTest.profile().replace(
                    "Соколова", "&lt;script&gt;Соколова&lt;/script&gt;"
                )
            ),
            Matchers.allOf(
                Matchers.containsString("&lt;script&gt;Соколова&lt;/script&gt;"),
                Matchers.not(Matchers.containsString("<script>Соколова"))
            )
        );
    }

    private static String profile() {
        return """
            <surok><user id="7"><username>Соколова</username></user>
                <school id="3"><name>Школа</name></school><navigation><schedule id="9"
                    ><name>Учебный год</name></schedule></navigation>
                <initial>С</initial><roles><role><name>TEACHER</name></role></roles>
                <csrf><parameter>_csrf</parameter><token>token</token></csrf></surok>
            """;
    }
}
