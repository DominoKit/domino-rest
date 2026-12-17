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
package org.dominokit.rest.jvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;
import org.dominokit.rest.shared.UrlEncodedForm;
import org.junit.Test;

public class UrlEncodedFormEncodingTest {

  @Test
  public void encodesSpacesDelimitersAndUnicodeAsUtf8() {
    UrlEncodedForm form = new UrlEncodedForm();
    form.append("email", "a b@example.com");
    form.append("password", "x&y=50%+1");
    form.append("unicode", "й");
    form.append("empty", "");

    assertEquals(
        "email=a+b%40example.com&password=x%26y%3D50%25%2B1&unicode=%D0%B9&empty=",
        JavaStandardRestfulRequest.encodeForm(form));
  }

  @Test
  public void encodesFieldNamesAndFormSpecificPunctuation() {
    UrlEncodedForm form = new UrlEncodedForm().append("key&name", "~!'()*");

    assertEquals("key%26name=%7E%21%27%28%29*", JavaStandardRestfulRequest.encodeForm(form));
  }

  @Test
  public void skipsNullValuesAndPreservesRepeatedNames() {
    UrlEncodedForm form = new UrlEncodedForm();
    form.append("email", "user@example.com");
    form.append("asuser", null);
    form.append("id", "1");
    form.append("id", "2");

    assertEquals("email=user%40example.com&id=1&id=2", JavaStandardRestfulRequest.encodeForm(form));
  }

  @Test
  public void nullFormEncodesAsAnEmptyBody() {
    assertEquals("", JavaStandardRestfulRequest.encodeForm(null));
  }

  @Test
  public void mapAdapterOmitsNullValuesAndAcceptsNullOrEmptyMaps() {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("first", "a b");
    values.put("omitted", null);
    values.put("empty", "");

    assertEquals(
        "first=a+b&empty=", JavaStandardRestfulRequest.encodeForm(UrlEncodedForm.fromMap(values)));
    assertEquals("", JavaStandardRestfulRequest.encodeForm(UrlEncodedForm.fromMap(null)));
    assertEquals(
        "",
        JavaStandardRestfulRequest.encodeForm(
            UrlEncodedForm.fromMap(java.util.Collections.emptyMap())));
  }

  @Test
  public void sendFormMapSetsContentTypeAndEncodesBody() {
    CapturingRequest request = new CapturingRequest();
    request.putHeader("content-type", "text/plain");
    request.putHeader("CONTENT-TYPE", "application/json");

    request.sendForm(java.util.Collections.singletonMap("value", "a&b=c"));

    assertEquals("value=a%26b%3Dc", request.body);
    assertEquals(1, request.getHeaders().size());
    assertEquals("application/x-www-form-urlencoded", request.getHeaders().get("Content-Type"));
  }

  @Test
  public void sendFormMapWithNullOrEmptyMapSendsAnEmptyBody() {
    CapturingRequest request = new CapturingRequest();

    request.sendForm(null);
    assertEquals("", request.body);
    request.sendForm(java.util.Collections.emptyMap());
    assertEquals("", request.body);
  }

  @Test
  public void fieldsViewCannotMutateForm() {
    UrlEncodedForm form = new UrlEncodedForm().append("id", "1");

    assertThrows(UnsupportedOperationException.class, () -> form.getFields().clear());
    assertEquals(1, form.getFields().size());
  }

  private static class CapturingRequest extends JavaStandardRestfulRequest {
    private String body;

    private CapturingRequest() {
      super("http://localhost/", "POST");
    }

    @Override
    public void send(String data) {
      body = data;
    }
  }
}
