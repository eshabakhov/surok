/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import com.eshabakhov.surok.federal.curriculum.LevelsLocalized;
import com.eshabakhov.surok.federal.curriculum.WeeksLocalized;
import com.eshabakhov.surok.school.building.BuildingDraft;
import com.eshabakhov.surok.school.building.input.BuildingInput;
import com.eshabakhov.surok.school.building.input.BuildingInputName;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests {@link XsltClasspath} transformations of school pages.
 * For example, school forms and building fragments retain safe navigation.
 *
 * @since 0.0.1
 */
final class XsltClasspathTest {

    /**
     * Public and signed-in page layouts place escaped maintenance text above their content.
     *
     * @param sheet Stylesheet name
     * @param view Page view
     */
    @ParameterizedTest
    @CsvSource({
        "home, home", "authentication, login", "authentication, register",
        "schools, list", "profile, profile", "error, error"
    })
    void displaysMaintenanceOnFullPages(final String sheet, final String view) {
        MatcherAssert.assertThat(
            "The maintenance notice was missing, misplaced or interpreted as markup",
            new XsltClasspath(
                String.format("xslt/%s.xsl", sheet), view, "Работы <b>20:00</b> & 21:00 МСК"
            ).transform("<surok/>"),
            Matchers.stringContainsInOrder(
                "<body>", "class=\"maintenance-notice\"",
                "Работы &lt;b&gt;20:00&lt;/b&gt; &amp; 21:00 МСК", "<main"
            )
        );
    }

    /**
     * Empty notices and partial responses have no banner or banner stylesheet.
     *
     * @param view School list view
     * @param notice Configured notice
     */
    @ParameterizedTest
    @CsvSource({"list, ''", "list, '   '", "list-fragment, Работы"})
    void omitsMaintenanceMarkup(final String view, final String notice) {
        MatcherAssert.assertThat(
            new XsltClasspath("xslt/schools.xsl", view, notice).transform("<surok/>"),
            Matchers.not(Matchers.containsString("maintenance"))
        );
    }

    /**
     * An initial search is quiet and a completed empty lookup explains its result.
     *
     * @param query Search term
     * @param missing Whether no matches should be reported
     */
    @ParameterizedTest
    @CsvSource({"'', false", "unknown, true"})
    void displaysAnEmptyEnrollmentSearch(final String query, final boolean missing) {
        final String html = new XsltClasspath("xslt/roster.xsl", "create").transform(
            String.format("<surok><school id=\"17\"/><search>%s</search></surok>", query)
        );
        MatcherAssert.assertThat(
            "The empty lookup offered enrollment or displayed the wrong search state",
            List.of(
                html.contains("action=\"/schools/17/users/create\""),
                html.contains("Учётная запись не найдена"), html.contains("id=\"roster-role\"")
            ),
            Matchers.contains(true, missing, false)
        );
    }

    /**
     * Search rows offer actions according to membership in the selected school.
     */
    @Test
    void displaysMembershipControlsInSearchResults() {
        MatcherAssert.assertThat(
            "The live results did not distinguish candidates from existing members",
            new XsltClasspath("xslt/roster.xsl", "create").transform(
                """
                <surok><school id="17"/><results>true</results>
                <candidate id="13" enrolled="false"><username>first</username></candidate>
                <candidate id="14" enrolled="true"><username>second</username></candidate>
                </surok>
                """
            ),
            Matchers.allOf(
                Matchers.containsString("data-member=\"/schools/17/users/13\""),
                Matchers.containsString("data-remove=\"/schools/17/users/14\""),
                Matchers.not(Matchers.containsString("data-member=\"/schools/17/users/14\"")),
                Matchers.not(Matchers.containsString("id=\"enrollment-search\""))
            )
        );
    }

    /**
     * Displays a selected school account with its local position.
     *
     * @param section Active roster section
     * @param title Expected section title
     */
    @ParameterizedTest
    @CsvSource({
        "'', Состав", "TEACHER, Педагоги", "STUDENT, Ученики",
        "DIRECTOR, Директор", "DEPUTY_DIRECTOR, Завучи"
    })
    void displaysTheSelectedUsers(final String section, final String title) {
        MatcherAssert.assertThat(
            "The roster omitted the active section or its user",
            new XsltClasspath("xslt/roster.xsl", section).transform(
                """
                <surok><school id="17"><name>Школа</name></school><users>
                <user id="13"><username>Сова</username><role><name>DEPUTY_DIRECTOR</name></role>
                </user></users></surok>
                """
            ),
            Matchers.allOf(
                Matchers.containsString(String.format("<h1>%s</h1>", title)),
                Matchers.stringContainsInOrder(
                    "id=\"roster-search\"", "class=\"roster-navigation\""
                ),
                Matchers.stringContainsInOrder(
                    ">Все</a>", ">Директор</a>", ">Завучи</a>", ">Педагоги</a>", ">Ученики</a>"
                ),
                Matchers.stringContainsInOrder("card-item-icon", "card-item-name", "Завуч"),
                Matchers.containsString("href=\"/schools/17/users/13\""),
                Matchers.containsString("Сова")
            )
        );
    }

    /**
     * Reads sorting from the page independently of the resource collection.
     *
     * @param stylesheet Page stylesheet
     * @param prefix Sorting control prefix
     * @param field Selected sorting field
     * @throws Exception If the page fixture cannot be read
     */
    @ParameterizedTest
    @CsvSource({
        "schools, schools, name", "buildings, buildings, name", "cabinets, cabinets, name",
        "school-classes, school-classes, name",
        "schedules, schedules, name", "subjects, subjects, name",
        "federal-curriculums, federal-curriculums, title",
        "federal-curriculum-requirements, requirements, grade"
    })
    void readsSortingFromThePage(
        final String stylesheet, final String prefix, final String field
    ) throws Exception {
        MatcherAssert.assertThat(
            "The page ignored the selected sorting outside its resource collection",
            new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list").transform(
                Files.readString(Path.of("src/test/resources/pages.xml")).replace(
                    "</surok>", String.format(
                        """
                        <sorts><sort><name>%s</name><direction>DESC</direction></sort></sorts>
                        </surok>
                        """, field
                    )
                )
            ),
            Matchers.containsString(String.format("class=\"%s-sort active\"", prefix))
        );
    }

    /**
     * Retains filter values supplied by page composition.
     *
     * @param stylesheet Page stylesheet
     * @param field Filter field
     * @throws Exception If the page fixture cannot be read
     */
    @ParameterizedTest
    @CsvSource({
        "schools, name", "buildings, name", "cabinets, name", "school-classes, name",
        "schedules, name", "subjects, name", "federal-curriculums, title"
    })
    void readsFiltersFromThePage(final String stylesheet, final String field) throws Exception {
        MatcherAssert.assertThat(
            "The page lost its filter value outside the resource collection",
            new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list").transform(
                Files.readString(Path.of("src/test/resources/pages.xml")).replace(
                    "</surok>", String.format(
                        """
                        <filters><filter><name>%s</name><value>Лицей №37</value></filter></filters>
                        </surok>
                        """, field
                    )
                )
            ),
            Matchers.containsString("value=\"Лицей №37\"")
        );
    }

    /**
     * Keeps schedule navigation independent of the displayed collection.
     *
     * @param stylesheet Page stylesheet
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "school", "buildings", "cabinets", "school-classes",
            "subjects", "schedules", "class-loads", "load-draft"
        }
    )
    void printsScheduleNavigationOutsideTheSchool(final String stylesheet) {
        final String page = new XsltClasspath(
            String.format("xslt/%s.xsl", stylesheet), "list"
        ).transform(
            """
            <surok><school id="13"><name>Лицей</name></school>
                <navigation><schedule id="29"><name>Полугодие</name></schedule></navigation>
                <schedule id="29"><name>Полугодие</name></schedule>
                <schedules><schedule id="41"><name>Архив</name></schedule></schedules>
            </surok>
            """
        );
        MatcherAssert.assertThat(
            "The sidebar lost its active schedule or used the displayed collection",
            page.substring(page.indexOf("<aside"), page.indexOf("</aside>")),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools/13/schedules/29\""),
                Matchers.containsString("sidebar-schedule-link active"),
                Matchers.containsString("Полугодие"),
                Matchers.not(Matchers.containsString("/schedules/41"))
            )
        );
    }

    /**
     * Keeps the schools link independent of collection data on the page.
     *
     * @param stylesheet Page stylesheet
     */
    @ParameterizedTest
    @ValueSource(strings = {"schedules", "federal-curriculums"})
    void linksToSchoolsWithoutCollectionData(final String stylesheet) {
        MatcherAssert.assertThat(
            "The administrator navigation lost the schools link without collection data",
            new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list").transform(
                """
                <surok><user><username>Администратор</username><admin>true</admin></user></surok>
                """
            ),
            Matchers.containsString("href=\"/schools\"")
        );
    }

    /**
     * Verifies federal navigation precedes school management on every page family.
     *
     * @param stylesheet Page stylesheet
     * @throws Exception If fixture data cannot be read
     */
    @ParameterizedTest
    @ValueSource(strings = {"schedules", "federal-curriculums"})
    void placesFederalNavigationBeforeSchoolManagement(final String stylesheet) throws Exception {
        final String page = new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list")
            .transform(Files.readString(Path.of("src/test/resources/pages.xml")));
        MatcherAssert.assertThat(
            "The federal navigation did not precede general and school navigation",
            page.substring(page.indexOf("<aside"), page.indexOf("</aside>")),
            Matchers.stringContainsInOrder(
                "Федеральный стандарт", "Планы", "Предметы", "Общее", "Школы"
            )
        );
    }

    /**
     * Verifies forms display translated titles while submitting stable codes.
     *
     * @param view Form view
     * @param stylesheet Page stylesheet
     * @param selection Selected attribute
     * @throws Exception If levels cannot be printed
     */
    @ParameterizedTest
    @CsvSource({
        "create, federal-curriculums, ' selected=\"\"'",
        "edit, federal-curriculum, ' selected=\"\"'"
    })
    void displaysRussianLevelsInCurriculumForms(
        final String view, final String stylesheet, final String selection
    ) throws Exception {
        MatcherAssert.assertThat(
            "The curriculum form lost Russian titles or changed the submitted level",
            new XsltClasspath(
                String.format("xslt/%s.xsl", stylesheet), view
            ).transform(
                new MediaXml("surok").with(
                    "levels", new LevelsLocalized(Locale.forLanguageTag("ru"))
                ).print().replace(
                    "</surok>",
                    """
                    <curriculum id="17"><level>BASIC</level></curriculum></surok>
                    """
                )
            ),
            Matchers.allOf(
                Matchers.containsString("value=\"PRIMARY\">Начальное общее образование</option>"),
                Matchers.containsString("value=\"SECONDARY\">Среднее общее образование</option>"),
                Matchers.containsString(
                    String.format(
                        "value=\"BASIC\"%s>Основное общее образование</option>", selection
                    )
                )
            )
        );
    }

    /**
     * Verifies forms display translated titles while submitting stable codes.
     *
     * @param view Form view
     * @param stylesheet Page stylesheet
     * @param selection Selected attribute
     * @throws Exception If weeks cannot be printed
     */
    @ParameterizedTest
    @CsvSource({
        "create, federal-curriculums, ' selected=\"\"'",
        "edit, federal-curriculum, ' selected=\"\"'"
    })
    void displaysRussianWeeksInCurriculumForms(
        final String view, final String stylesheet, final String selection
    ) throws Exception {
        MatcherAssert.assertThat(
            "The curriculum form lost Russian titles or changed the submitted week",
            new XsltClasspath(
                String.format("xslt/%s.xsl", stylesheet), view
            ).transform(
                new MediaXml("surok").with(
                    "weeks", new WeeksLocalized(Locale.forLanguageTag("ru"))
                ).print().replace(
                    "</surok>",
                    """
                    <curriculum id="17"><week>SIX_DAYS</week></curriculum></surok>
                    """
                )
            ),
            Matchers.allOf(
                Matchers.containsString("value=\"FIVE_DAYS\">Пятидневная</option>"),
                Matchers.containsString(
                    String.format(
                        "value=\"SIX_DAYS\"%s>Шестидневная</option>", selection
                    )
                )
            )
        );
    }

    /**
     * Verifies headers use build metadata even with unfiltered stylesheets.
     *
     * @param stylesheet Page stylesheet
     * @param directory Isolated build metadata directory
     * @throws Exception If metadata cannot be prepared or the page cannot be rendered
     */
    @ParameterizedTest
    @ValueSource(strings = {"schools", "federal-curriculums"})
    void displaysVersionFromBuildMetadata(
        final String stylesheet, @TempDir final Path directory
    ) throws Exception {
        final String version = String.format("%s-SNAPSHOT", UUID.randomUUID());
        Files.writeString(
            Files.createDirectories(directory.resolve("META-INF"))
                .resolve("build-info.properties"),
            String.format("build.version=%s%n", version)
        );
        final Thread thread = Thread.currentThread();
        @SuppressWarnings("PMD.UnnecessaryLocalRule")
        final ClassLoader previous = thread.getContextClassLoader();
        try (
            URLClassLoader loader = new URLClassLoader(
                new URL[]{
                    directory.toUri().toURL(),
                    Path.of("src", "main", "resources").toUri().toURL(),
                },
                ClassLoader.getPlatformClassLoader()
            )
        ) {
            thread.setContextClassLoader(loader);
            MatcherAssert.assertThat(
                "Page header ignored the version in build metadata",
                new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list")
                    .transform("<surok><school><name>Лицей</name></school></surok>"),
                Matchers.containsString(
                    String.format("class=\"app-header-logo-version\">v%s</span>", version)
                )
            );
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    /** Verifies fragments do not contain the page layout. */
    @Test
    void escapesSchoolNamesInListFragments() {
        MatcherAssert.assertThat(
            "School fragment exposed markup or included page chrome",
            new XsltClasspath("xslt/schools.xsl", "list-fragment").transform(
                """
                <surok><schools><school id="7"><name>Школа &lt;script&gt;</name></school>\
                </schools></surok>\
                """
            ),
            Matchers.allOf(
                Matchers.containsString("Школа &lt;script&gt;"),
                Matchers.not(Matchers.containsString("<html"))
            )
        );
    }

    /** Verifies the creation form submits its CSRF token as a hidden field. */
    @Test
    void includesCsrfInSchoolCreationForm() {
        MatcherAssert.assertThat(
            "School creation form lost its hidden CSRF field",
            new XsltClasspath("xslt/schools.xsl", "create").transform(
                "<surok><csrf><parameter>_csrf</parameter><token>токен</token></csrf></surok>"
            ),
            Matchers.containsString("<input name=\"_csrf\" type=\"hidden\" value=\"токен\"")
        );
    }

    /** Verifies the edit page provides the CSRF token and header name to JavaScript. */
    @Test
    void exposesCsrfMetadataForSchoolUpdates() {
        MatcherAssert.assertThat(
            "School edit page omitted the CSRF token or header name for the PUT request",
            new XsltClasspath("xslt/school.xsl", "edit").transform(
                """
                <surok>
                    <csrf><header>X-XSRF-TOKEN</header><token>токен</token></csrf>
                    <school id="7"><name>Лицей</name></school>
                </surok>
                """
            ),
            Matchers.allOf(
                Matchers.containsString("<meta name=\"_csrf\" content=\"токен\""),
                Matchers.containsString("<meta name=\"_csrf_header\" content=\"X-XSRF-TOKEN\"")
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"building", "cabinet"})
    void escapesNamesWithoutIncludingPageChrome(final String entity) {
        MatcherAssert.assertThat(
            "Fragment lost its data, exposed markup or included a full page",
            new XsltClasspath(String.format("xslt/%ss.xsl", entity), "list-fragment").transform(
                String.format(
                    """
                    <surok>
                        <school id="3"><name>Школа</name></school>
                        <building id="4"><name>Корпус</name></building>
                        <%1$ss offset="1" limit="15" total="1"
                            totalPages="1" hasNext="false" hasPrev="false"><%1$s id="7"
                        ><name>Зал &lt;script&gt;проверка&lt;/script&gt;</name></%1$s>
                        </%1$ss>
                    </surok>
                    """, entity
                )
            ),
            Matchers.allOf(
                Matchers.containsString("Зал &lt;script&gt;проверка&lt;/script&gt;"),
                Matchers.containsString("data-id=\"7\""),
                Matchers.not(Matchers.containsString("<html"))
            )
        );
    }

    @ParameterizedTest
    @CsvSource({"building, list", "building, create", "cabinet, list", "cabinet, create"})
    void keepsCollectionRowsOutOfSelectedNavigation(final String entity, final String view) {
        final String printed = XsltClasspathTest.page(entity, view, false);
        MatcherAssert.assertThat(
            "Collection navigation selected a row or lost school schedules",
            printed.substring(printed.indexOf("<aside"), printed.indexOf("</aside>")),
            Matchers.allOf(
                Matchers.containsString("href=\"/schools/3/schedules/5\""),
                Matchers.containsString("Первое полугодие"),
                Matchers.not(Matchers.containsString("Южный зал"))
            )
        );
    }

    @ParameterizedTest
    @CsvSource({"building, details", "building, edit", "cabinet, details", "cabinet, edit"})
    void keepsSelectedNavigationOnEntityPages(final String entity, final String view) {
        final String printed = XsltClasspathTest.page(entity, view, false);
        MatcherAssert.assertThat(
            "Entity pages lost the selected building or cabinet in navigation",
            printed.substring(printed.indexOf("<aside"), printed.indexOf("</aside>")),
            Matchers.containsString("Южный зал")
        );
    }

    @ParameterizedTest
    @CsvSource({"building, 'Например: Корпус 1'", "cabinet, 'Например: Кабинет 301'"})
    void keepsCreationFormsEmpty(final String entity, final String example) {
        MatcherAssert.assertThat(
            "Creation form lost its guidance or copied an existing name",
            XsltClasspathTest.page(entity, "create", false),
            Matchers.allOf(
                Matchers.containsString("Заполните данные для создания"),
                Matchers.containsString(String.format("placeholder=\"%s\"", example)),
                Matchers.containsString("value=\"\""),
                Matchers.not(Matchers.containsString("value=\"Южный зал\"")),
                Matchers.not(Matchers.containsString("class=\"error-message\""))
            )
        );
    }

    /**
     * Uses the supplied building fields even before the building is saved.
     *
     * @throws Exception If the building cannot be printed
     */
    @Test
    void fillsTheCreationFormFromTheBuilding() throws Exception {
        MatcherAssert.assertThat(
            "The creation form ignored the supplied building or exposed its name as markup",
            new MediaXslt(
                new MediaXml("surok"), new XsltClasspath("xslt/buildings.xsl", "create")
            ).with(
                "building", new BuildingDraft(
                    new BuildingInputName(new BuildingInput(), "Флигель \"В\" & Б")
                )
            ).print(),
            Matchers.containsString("value=\"Флигель &quot;В&quot; &amp; Б\"")
        );
    }

    /**
     * Uses a single object for form fields even when collection rows are present.
     *
     * @param entity Single entity element
     * @param stylesheet Form stylesheet
     * @param field Entered field
     */
    @ParameterizedTest
    @CsvSource({
        "school, schools, name", "cabinet, cabinets, name",
        "schedule, schedules, name", "subject, subjects, name",
        "schoolClass, school-classes, litera", "curriculum, federal-curriculums, title"
    })
    void fillsCreationFieldsFromTheSingleObject(
        final String entity, final String stylesheet, final String field
    ) {
        MatcherAssert.assertThat(
            "The creation form ignored the single object or copied a collection row",
            new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "create").transform(
                String.format(
                    """
                    <surok><%1$s><%2$s>Новые данные</%2$s></%1$s>
                    <%1$ss><%1$s><%2$s>Чужие данные</%2$s></%1$s></%1$ss></surok>
                    """, entity, field
                )
            ),
            Matchers.allOf(
                Matchers.containsString("value=\"Новые данные\""),
                Matchers.not(Matchers.containsString("value=\"Чужие данные\""))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"building", "cabinet"})
    void printsValidationErrorsOnCreationForms(final String entity) {
        MatcherAssert.assertThat(
            "Invalid form submissions must show the existing validation message",
            XsltClasspathTest.page(entity, "create", true),
            Matchers.allOf(
                Matchers.containsString("class=\"error-message\""),
                Matchers.containsString("Название не может быть пустым"),
                Matchers.containsString("name=\"_csrf\" type=\"hidden\" value=\"token\"")
            )
        );
    }

    /**
     * Verifies the forms use the collection and item URLs with their CSRF data.
     *
     * @param entity Resource name
     * @param path Collection URL
     */
    @ParameterizedTest
    @CsvSource({"building, /schools/3/buildings", "cabinet, /schools/3/buildings/4/cabinets"})
    void connectsFormsToCanonicalRoutes(final String entity, final String path) {
        MatcherAssert.assertThat(
            "The forms lost their canonical actions or CSRF metadata",
            List.of(
                XsltClasspathTest.page(entity, "create", false),
                XsltClasspathTest.page(entity, "edit", false)
            ),
            Matchers.contains(
                Matchers.containsString(String.format("action=\"%s\"", path)),
                Matchers.allOf(
                    Matchers.containsString(String.format("action=\"%s/7\"", path)),
                    Matchers.containsString(String.format("id=\"%s-edit-form\"", entity)),
                    Matchers.containsString(String.format("src=\"/js/school/%s-edit.js\"", entity)),
                    Matchers.containsString("<meta name=\"_csrf\" content=\"token\""),
                    Matchers.containsString("<meta name=\"_csrf_header\" content=\"X-XSRF-TOKEN\"")
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"building", "cabinet"})
    void keepsEditingValues(final String entity) {
        MatcherAssert.assertThat(
            "Editing must keep the current name without creation guidance",
            XsltClasspathTest.page(entity, "edit", false),
            Matchers.allOf(
                Matchers.containsString("value=\"Южный зал\""),
                Matchers.not(Matchers.containsString("placeholder=\"Например:")),
                Matchers.containsString("Сохранить")
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"building", "cabinet"})
    void keepsPaginationControls(final String entity) {
        MatcherAssert.assertThat(
            "Collection fragments lost page navigation or page-size choices",
            XsltClasspathTest.page(entity, "list-fragment", false),
            Matchers.allOf(
                Matchers.containsString("class=\"pagination-btn pagination-prev\""),
                Matchers.containsString("class=\"pagination-btn pagination-next\""),
                Matchers.containsString("class=\"pagination-btn active\""),
                Matchers.containsString("data-limit=\"15\""),
                Matchers.containsString("data-limit=\"30\""),
                Matchers.containsString("data-limit=\"50\""),
                Matchers.containsString("class=\"pagination-ellipsis\"")
            )
        );
    }

    @ParameterizedTest
    @CsvSource({
        "building, ASC, &uarr;", "building, DESC, &darr;", "building, NONE, ↕",
        "cabinet, ASC, &uarr;", "cabinet, DESC, &darr;", "cabinet, NONE, ↕"
    })
    void showsNameSorting(final String entity, final String direction, final String icon) {
        String active = "";
        if (!"NONE".equals(direction)) {
            active = " active";
        }
        for (final String view : List.of("list", "list-fragment")) {
            MatcherAssert.assertThat(
                new XsltClasspath(String.format("xslt/%ss.xsl", entity), view).transform(
                    XsltClasspathTest.document(entity, view, false).replace(
                        "</surok>",
                        String.format(
                            """
                            <sorts><sort><name>name</name><direction>%s</direction></sort>
                            </sorts></surok>
                            """, direction
                        )
                    )
                ),
                Matchers.allOf(
                    Matchers.containsString("data-sort=\"name\""),
                    Matchers.containsString(
                        String.format("class=\"%ss-sort%s\"", entity, active)
                    ),
                    Matchers.containsString(
                        String.format("class=\"%ss-sort-icon\">%s</span>", entity, icon)
                    ),
                    Matchers.not(Matchers.containsString("data-sort=\"id\""))
                )
            );
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"federal-curriculums", "federal-curriculum", "federal-curriculum-requirements"}
    )
    void hidesFederalEditingControlsFromReaders(final String stylesheet) {
        MatcherAssert.assertThat(
            "A reader page exposed federal editing controls or lost the standard navigation",
            new XsltClasspath(String.format("xslt/%s.xsl", stylesheet), "list").transform(
                String.format(
                    """
                    <surok><user><admin>false</admin></user>%1$s
                    <curriculums>%1$s</curriculums></surok>
                    """, """
                    <curriculum id="17"><title>Основной план</title>
                    <requirements><requirement id="23"
                    ><grade>5</grade><partType>MANDATORY</partType>
                    <subject id="1"><origin>FEDERAL</origin><name>Математика</name></subject>
                    <hours>5</hours></requirement></requirements>
                    </curriculum>
                    """
                )
            ),
            Matchers.allOf(
                Matchers.containsString("Основной план"),
                Matchers.containsString("Федеральный стандарт"),
                Matchers.containsString("href=\"/federal/curriculums\""),
                Matchers.containsString("href=\"/federal/subjects\""),
                Matchers.not(Matchers.containsString("href=\"/federal/curriculums/create\"")),
                Matchers.not(Matchers.containsString("href=\"/federal/curriculums/17/edit\"")),
                Matchers.not(Matchers.containsString("class=\"requirements-add\"")),
                Matchers.not(Matchers.containsString("class=\"requirement-action")),
                Matchers.not(Matchers.containsString("btn-delete-curriculum"))
            )
        );
    }

    @Test
    void offersCatalogueSubjectsAndExplicitAdditionalLimits() {
        MatcherAssert.assertThat(
            "Requirement forms accepted free text or omitted the additional hours limit",
            new XsltClasspath("xslt/federal-curriculum-requirements.xsl", "list").transform(
                """
                <surok><user><admin>true</admin></user>
                <csrf><parameter>_csrf</parameter><token>защита</token></csrf>
                <subjects><subject id="29"><name>Физика</name></subject></subjects>
                <firstGrade>5</firstGrade><lastGrade>9</lastGrade>
                <curriculum id="17"><title>План</title><requirements/></curriculum>
                <requirement><grade></grade><partType>MANDATORY</partType><hours/></requirement>
                </surok>
                """
            ),
            Matchers.allOf(
                Matchers.containsString("<select id=\"subject-name\""),
                Matchers.containsString("<select id=\"filter-subject\""),
                Matchers.containsString("value=\"Физика\""),
                Matchers.containsString("/federal/curriculums/17/requirements"),
                Matchers.containsString("value=\"OPTIONAL\""),
                Matchers.containsString("name=\"hours\""),
                Matchers.containsString("name=\"selection\""),
                Matchers.containsString(">Дополнительные предметы</option>"),
                Matchers.not(Matchers.containsString("id=\"requirement-kind\"")),
                Matchers.not(Matchers.containsString("id=\"maximum-hours\"")),
                Matchers.containsString("name=\"_csrf\""),
                Matchers.containsString("min=\"0\""),
                Matchers.not(Matchers.containsString("<input id=\"subject-name\""))
            )
        );
    }

    @Test
    void identifiesAdditionalSubjectsOnTheLoadPage() throws Exception {
        MatcherAssert.assertThat(
            "The load page did not explain how additional hours are counted",
            new XsltClasspath("xslt/class-loads.xsl", "list").transform(
                Files.readString(Path.of("src/test/resources/pages.xml"))
                    .replace("<origin>FEDERAL</origin>", "<origin>SCHOOL</origin>")
            ),
            Matchers.allOf(
                Matchers.containsString("class=\"load-additional\">Вариативная</span>"),
                Matchers.containsString("учитываются в вариативной нагрузке класса")
            )
        );
    }

    private static String page(final String entity, final String view, final boolean error) {
        return new XsltClasspath(String.format("xslt/%ss.xsl", entity), view)
            .transform(XsltClasspathTest.document(entity, view, error));
    }

    private static String document(
        final String entity, final String view, final boolean error
    ) {
        String building = "";
        if ("cabinet".equals(entity)) {
            building = "<building id=\"4\"><name>Учебный корпус</name></building>";
        }
        return String.format(
            """
            <surok>
                <school id="3"><name>Школа</name></school><navigation><schedule id="5"
                ><name>Первое полугодие</name></schedule></navigation>
                %2$s%4$s<error>%3$s</error>
                <csrf><parameter>_csrf</parameter><token>token</token>
                    <header>X-XSRF-TOKEN</header></csrf>
                <%1$ss offset="5" limit="15" total="150"
                    totalPages="10" hasNext="true" hasPrev="true"><%1$s id="7"
                ><name>Южный зал</name></%1$s>
                </%1$ss>
            </surok>
            """, entity, building, error,
            switch (view) {
                case "create" -> String.format("<%1$s><name></name></%1$s>", entity);
                case "details", "edit" -> String.format(
                    "<%1$s id=\"7\"><name>Южный зал</name></%1$s>", entity
                );
                case null, default -> "";
            }
        );
    }
}
