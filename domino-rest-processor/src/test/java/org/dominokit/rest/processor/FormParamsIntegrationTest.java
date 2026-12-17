/*
 * Copyright © 2019 Dominokit
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.dominokit.rest.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.ws.rs.core.MediaType;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import org.dominokit.rest.processor.resources.FormParamsClassConsumesResource;
import org.dominokit.rest.processor.resources.FormParamsResource;
import org.dominokit.rest.shared.UrlEncodedForm;
import org.dominokit.rest.shared.request.DominoRestContext;
import org.dominokit.rest.shared.request.RestConfig;
import org.dominokit.rest.shared.request.ServerRequest;
import org.glassfish.jersey.server.ResourceConfig;
import org.junit.jupiter.api.Test;

public class FormParamsIntegrationTest extends IntegrationTestBase {

  @Override
  protected void registerResources(ResourceConfig config) {
    config.register(FormParamsResource.class);
    config.register(FormParamsClassConsumesResource.class);
  }

  @Test
  void sendsFormWithEncodedDelimitersDefaultsAndMixedParameters() throws Exception {
    String email = "a b@example.com";
    String password = "secret&mode=read%+write";
    ServerRequest<UrlEncodedForm, TestResponse> request =
        FormParamsServiceFactory.INSTANCE.login(
            email, password, null, null, "en-US", "request-123");
    assertThat(headerValue(request, "Content-Type")).isEqualTo("application/x-www-form-urlencoded");

    Result<TestResponse> result = executeRequest(request.setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("email")).containsExactly(email);
    assertThat(result.successBody.getQueryParameters().get("password")).containsExactly(password);
    assertThat(result.successBody.getQueryParameters().get("asuser")).containsExactly("<absent>");
    assertThat(result.successBody.getQueryParameters().get("role")).containsExactly("guest");
    assertThat(result.successBody.getQueryParameters().get("locale")).containsExactly("en-US");
    assertThat(result.successBody.getQueryParameters().get("requestId"))
        .containsExactly("request-123");
  }

  @Test
  void preservesExplicitEmptyValueAndUsesFormParamAnnotationName() throws Exception {
    Result<TestResponse> result =
        executeRequest(
            FormParamsServiceFactory.INSTANCE
                .login("user@example.com", "safe", "tenant-7", "", "en", "request-456")
                .setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("asuser")).containsExactly("tenant-7");
    assertThat(result.successBody.getQueryParameters()).doesNotContainKey("asUser");
    assertThat(result.successBody.getQueryParameters().get("role")).containsExactly("");
  }

  @Test
  void infersFormContentTypeWhenConsumesIsOmitted() throws Exception {
    ServerRequest<UrlEncodedForm, TestResponse> request =
        FormParamsServiceFactory.INSTANCE.plain("user@example.com");
    assertThat(headerValue(request, "Content-Type")).isEqualTo("application/x-www-form-urlencoded");

    Result<TestResponse> result = executeRequest(request.setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("email"))
        .containsExactly("user@example.com");
  }

  @Test
  void repeatsListValuesAsSeparateFields() throws Exception {
    Result<TestResponse> result =
        executeRequest(
            FormParamsServiceFactory.INSTANCE
                .ids(Arrays.asList(1L, 2L), 2)
                .setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("id")).containsExactly("1", "2");
    assertThat(result.successBody.getQueryParameters().get("count")).containsExactly("2");
  }

  @Test
  void supportsSetAndSortedSetValuesAndEmptyCollections() throws Exception {
    Set<String> items = new LinkedHashSet<>(Arrays.asList("north&west", "east=west"));
    SortedSet<String> sortedItems = new TreeSet<>(Arrays.asList("zeta", "alpha"));
    Result<TestResponse> result =
        executeRequest(
            FormParamsServiceFactory.INSTANCE.sets(items, sortedItems).setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("item"))
        .containsExactlyInAnyOrder("north&west", "east=west");
    assertThat(result.successBody.getQueryParameters().get("sorted"))
        .containsExactly("alpha", "zeta");

    Result<TestResponse> emptyResult =
        executeRequest(
            FormParamsServiceFactory.INSTANCE
                .sets(java.util.Collections.emptySet(), java.util.Collections.emptySortedSet())
                .setServiceRoot(baseUrl));
    assertTrue(emptyResult.isSuccess());
    assertThat(emptyResult.successBody.getQueryParameters().get("item")).isEmpty();
    assertThat(emptyResult.successBody.getQueryParameters().get("sorted")).isEmpty();
  }

  @Test
  void repeatsArrayValuesAgainstJakartaRest31Server() throws Exception {
    Result<TestResponse> result =
        executeRequest(
            FormParamsServiceFactory.INSTANCE
                .tags(new String[] {"north&west", null, "east=west"})
                .setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("tag"))
        .containsExactly("north&west", "east=west");
  }

  @Test
  void formatsDateUsingConfiguredDateParamFormatter() {
    RestConfig config = DominoRestContext.make().getConfig();
    RestConfig.DateParamFormatter originalFormatter = config.getDateParamFormatter();
    try {
      config.setDateParamFormatter((date, pattern) -> pattern + ":" + date.getTime());
      ServerRequest<UrlEncodedForm, TestResponse> request =
          FormParamsServiceFactory.INSTANCE.formattedDate(new Date(123456789L));

      assertThat(request.requestBean().getFields())
          .extracting(UrlEncodedForm.Field::name)
          .containsExactly("created");
      assertThat(request.requestBean().getFields())
          .extracting(UrlEncodedForm.Field::value)
          .containsExactly("custom:123456789");
    } finally {
      config.setDateParamFormatter(originalFormatter);
    }
  }

  @Test
  void encodesBeanParamFieldsAndKeepsItsQueryAndHeaderFields() throws Exception {
    FormParamsBean params = new FormParamsBean();
    params.accountId = "account&42";
    params.locale = "fr-CA";
    params.trace = "trace-789";
    ServerRequest<UrlEncodedForm, TestResponse> request =
        FormParamsServiceFactory.INSTANCE.beanForm(params);
    assertThat(headerValue(request, "Content-Type")).isEqualTo("application/x-www-form-urlencoded");

    Result<TestResponse> result = executeRequest(request.setServiceRoot(baseUrl));

    assertTrue(result.isSuccess());
    assertThat(result.successBody.getQueryParameters().get("accountId"))
        .containsExactly("account&42");
    assertThat(result.successBody.getQueryParameters().get("locale")).containsExactly("fr-CA");
    assertThat(result.successBody.getQueryParameters().get("trace")).containsExactly("trace-789");
  }

  @Test
  void honorsClassLevelConsumesAndMethodLevelOverride() throws Exception {
    ServerRequest<UrlEncodedForm, TestResponse> formRequest =
        FormParamsClassConsumesServiceFactory.INSTANCE.token("token+&42");
    assertThat(headerValue(formRequest, "Content-Type"))
        .isEqualTo("application/x-www-form-urlencoded");
    Result<TestResponse> formResult = executeRequest(formRequest.setServiceRoot(baseUrl));
    assertTrue(formResult.isSuccess());
    assertThat(formResult.successBody.getQueryParameters().get("accountToken"))
        .containsExactly("token+&42");

    ServerRequest<String, TestResponse> textRequest =
        FormParamsClassConsumesServiceFactory.INSTANCE.raw("plain text body");
    assertThat(headerValue(textRequest, "Content-Type")).isEqualTo(MediaType.TEXT_PLAIN);
    Result<TestResponse> textResult = executeRequest(textRequest.setServiceRoot(baseUrl));
    assertTrue(textResult.isSuccess());
    assertThat(textResult.successBody.getQueryParameters().get("body"))
        .containsExactly("plain text body");
  }

  private static String headerValue(ServerRequest<?, ?> request, String name) {
    return request.headers().entrySet().stream()
        .filter(entry -> entry.getKey().equalsIgnoreCase(name))
        .map(Map.Entry::getValue)
        .findFirst()
        .orElse(null);
  }
}
