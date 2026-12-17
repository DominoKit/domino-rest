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
package org.dominokit.rest.js;

import com.google.gwt.junit.client.GWTTestCase;
import java.util.LinkedHashMap;
import java.util.Map;
import org.dominokit.rest.shared.UrlEncodedForm;

public class JsRestfulRequestGwtTest extends GWTTestCase {

  @Override
  public String getModuleName() {
    return "org.dominokit.rest.RestTest";
  }

  public void testUrlSearchParamsEncodesRepeatedFormFields() {
    UrlEncodedForm form =
        new UrlEncodedForm()
            .append("email", "a b@example.com")
            .append("password", "x&y=50%+1")
            .append("unicode", "й")
            .append("empty", "")
            .append("omitted", null)
            .append("role", "admin")
            .append("role", "reviewer");

    assertEquals(
        "email=a+b%40example.com&password=x%26y%3D50%25%2B1&unicode=%D0%B9&empty=&role=admin&role=reviewer",
        JsRestfulRequest.encodeForm(form));
  }

  public void testMapAdapterHandlesNullAndEmptyValues() {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("first", "a b");
    values.put("omitted", null);
    values.put("empty", "");

    assertEquals("first=a+b&empty=", JsRestfulRequest.encodeForm(UrlEncodedForm.fromMap(values)));
    assertEquals("", JsRestfulRequest.encodeForm(UrlEncodedForm.fromMap(null)));
  }

  public void testEncodesFieldNamesAndFormSpecificPunctuation() {
    UrlEncodedForm form = new UrlEncodedForm().append("key&name", "~!'()*");

    assertEquals("key%26name=%7E%21%27%28%29*", JsRestfulRequest.encodeForm(form));
  }

  public void testContentTypeOverrideRemovesAllCaseVariants() {
    JsRestfulRequest request = new JsRestfulRequest("http://localhost/", "POST");
    request.putHeader("content-type", "text/plain");
    request.putHeader("CONTENT-TYPE", "application/json");

    request.setContentType("application/x-www-form-urlencoded");

    Map<String, String> headers = request.getHeaders();
    assertEquals(1, headers.size());
    assertEquals("application/x-www-form-urlencoded", headers.get("Content-Type"));
  }

  public void testSendFormMapHandlesNullMapAndReservedValues() {
    CapturingRequest request = new CapturingRequest();
    request.putHeader("content-type", "text/plain");
    request.putHeader("CONTENT-TYPE", "application/json");
    Map<String, String> values = new LinkedHashMap<>();
    values.put("value", "a&b=c");
    values.put("omitted", null);

    request.sendForm(values);

    assertEquals("value=a%26b%3Dc", request.body);
    assertEquals(1, request.getHeaders().size());
    assertEquals("application/x-www-form-urlencoded", request.getHeaders().get("Content-Type"));

    request.sendForm(null);
    assertEquals("", request.body);
  }

  private static class CapturingRequest extends JsRestfulRequest {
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
