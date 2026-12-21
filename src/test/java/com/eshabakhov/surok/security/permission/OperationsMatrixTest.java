/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.security.OperationsFake;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserAccountRole;
import java.util.List;
import java.util.Locale;
import java.util.stream.StreamSupport;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Matrix operations retain their domain contract and collection representations.
 * For example, an empty operation catalogue still prints a JSON array.
 *
 * @since 0.0.1
 */
final class OperationsMatrixTest {

    /**
     * Preserves empty collections in JSON and XML.
     *
     * @throws Exception If the matrix cannot be printed
     */
    @Test
    void printsAnEmptyOperationCollection() throws Exception {
        final Operations matrix = new OperationsMatrix(
            new OperationsFake(List.of()), Locale.forLanguageTag("ru")
        );
        MatcherAssert.assertThat(
            "The empty matrix lost its collection representation",
            List.of(
                matrix.print(new MediaJson()).print().toString(),
                matrix.print(new MediaXml("operations")).print()
            ),
            Matchers.contains("{\"items\":[]}", "<operations></operations>")
        );
    }

    /**
     * Returns only resource operations while preserving their permissions.
     *
     * @throws Exception If the operation catalogue cannot be read
     */
    @Test
    void excludesFormRoutesAndPreservesOperationAccess() throws Exception {
        final Operations catalog = new OpenApiYaml().operations();
        final Operations matrix = new OperationsMatrix(
            new OperationsFake(
                List.of(
                    catalog.operation("Buildings.form"), catalog.operation("Buildings.remove"),
                    catalog.operation("Buildings.edit")
                )
            ), Locale.forLanguageTag("ru")
        );
        final Operation operation = matrix.operation("Buildings.remove");
        MatcherAssert.assertThat(
            "The matrix exposed form routes or changed the resource operation's access",
            List.of(
                StreamSupport.stream(matrix.iterate().spliterator(), false)
                    .map(Operation::identifier).toList(),
                operation.permission(new UserAccountRole(Roles.RoleEnum.ADMIN)).allows(),
                operation.permission(new UserAccountRole(Roles.RoleEnum.TEACHER)).allows()
            ),
            Matchers.contains(List.of("Buildings.remove"), true, false)
        );
    }
}
