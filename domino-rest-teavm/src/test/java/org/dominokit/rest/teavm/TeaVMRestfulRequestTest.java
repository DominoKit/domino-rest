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
package org.dominokit.rest.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicReference;
import org.dominokit.rest.TeaVMRest;
import org.dominokit.rest.shared.Response;
import org.dominokit.rest.shared.RestfulRequest;
import org.dominokit.rest.shared.UrlEncodedForm;
import org.dominokit.rest.shared.regex.DominoCompiledPattern;
import org.dominokit.rest.shared.request.RequestTimeoutException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.jso.ajax.XMLHttpRequest;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class TeaVMRestfulRequestTest {

  @Test
  public void sendsJsonAndReadsResponseMetadata() {
    XMLHttpRequest xhr = fakeRequest();
    TeaVMRestfulRequest request = new TeaVMRestfulRequest("/sample", "POST", xhr);
    AtomicReference<Response> response = new AtomicReference<>();
    AtomicReference<Throwable> error = new AtomicReference<>();
    request.putHeader("X-Request", "sample").onSuccess(response::set).onError(error::set);

    request.sendJson("{\"name\":\"TeaVM\"}");

    assertNull(error.get());
    assertEquals("POST", captured(xhr, "method"));
    assertEquals("/sample", captured(xhr, "url"));
    assertEquals("{\"name\":\"TeaVM\"}", captured(xhr, "body"));
    assertEquals("sample", capturedHeader(xhr, "X-Request"));
    assertEquals("application/json", capturedHeader(xhr, "Content-Type"));
    assertEquals(200, response.get().getStatusCode());
    assertEquals("OK", response.get().getStatusText());
    assertEquals("{\"id\":7}", response.get().getBodyAsString());
    assertEquals("text/plain", response.get().getHeader("Content-Type").get(0));
    assertEquals("two:parts", response.get().getHeaders().get("X-Trace").get(0));
  }

  @Test
  public void encodesRepeatedUrlEncodedFormFields() {
    XMLHttpRequest xhr = fakeRequest();
    TeaVMRestfulRequest request = new TeaVMRestfulRequest("/form", "POST", xhr);
    request.onSuccess(response -> {}).onError(error -> {});

    request.sendUrlEncodedForm(
        new UrlEncodedForm().append("tag", "first value").append("tag", "x&y!~()"));

    assertEquals("tag=first+value&tag=x%26y%21%7E%28%29", captured(xhr, "body"));
    assertEquals("application/x-www-form-urlencoded", capturedHeader(xhr, "Content-Type"));
  }

  @Test
  public void regexEngineHandlesFlagsGroupsAndEmptyMatches() {
    TeaVMRegexEngine regex = new TeaVMRegexEngine();
    assertTrue(regex.matches("sample", "SAMPLE", "i"));

    DominoCompiledPattern pattern = regex.compile("([a-z]+)([0-9]+)", "i");
    assertEquals(
        "<TeaVM:42>",
        regex.replaceAll(
            "TeaVM42", pattern, match -> "<" + match.group(1) + ":" + match.group(2) + ">"));
    assertEquals("_a_b", regex.replaceAll("ab", regex.compile("(?=.)"), match -> "_"));
  }

  @Test
  public void abortSuppressesTheReadyStateCallback() {
    XMLHttpRequest xhr = fakeRequest();
    TeaVMRestfulRequest request = new TeaVMRestfulRequest("/cancel", "GET", xhr);
    AtomicReference<Response> response = new AtomicReference<>();
    request.onSuccess(response::set).onError(error -> {});

    request.abort();
    setReadyStateForTest(xhr);

    assertTrue(capturedBoolean(xhr, "aborted"));
    assertNull(response.get());
  }

  @Test
  public void timeoutAbortsAndReportsTimeoutOnce() {
    XMLHttpRequest xhr = fakeRequest();
    TeaVMRestfulRequest request = new TeaVMRestfulRequest("/timeout", "GET", xhr);
    AtomicReference<Throwable> error = new AtomicReference<>();
    request.onSuccess(response -> {}).onError(error::set);

    request.handleTimeout();
    setReadyStateForTest(xhr);

    assertTrue(capturedBoolean(xhr, "aborted"));
    assertTrue(error.get() instanceof RequestTimeoutException);
  }

  @Test
  public void bootstrapInstallsTheTeaVMRequestFactory() {
    TeaVMRest.initDefaults();

    assertTrue(RestfulRequest.factory() instanceof TeaVMRestfulRequestFactory);
    assertTrue(TeaVMServiceRoot.get().startsWith("http"));
  }

  @JSBody(
      script =
          "return {readyState:0,status:200,statusText:'OK',responseText:'{\"id\":7}',responseType:'',"
              + "headers:{},method:'',url:'',body:'',aborted:false,"
              + "open:function(method,url){this.method=method;this.url=url;},"
              + "setRequestHeader:function(name,value){this.headers[name]=value;},"
              + "getResponseHeader:function(name){return name==='Content-Type'?'text/plain':null;},"
              + "getAllResponseHeaders:function(){return 'Content-Type: text/plain\\r\\nX-Trace: two:parts\\r\\n';},"
              + "send:function(body){this.body=body;this.readyState=4;if(this.onreadystatechange)this.onreadystatechange();},"
              + "addEventListener:function(){},removeEventListener:function(){},dispatchEvent:function(){return true;},"
              + "abort:function(){this.aborted=true;this.readyState=4;if(this.onreadystatechange)this.onreadystatechange();}};")
  private static native XMLHttpRequest fakeRequest();

  @JSBody(
      params = {"request", "property"},
      script = "return request[property];")
  private static native String captured(XMLHttpRequest request, String property);

  @JSBody(
      params = {"request", "name"},
      script = "return request.headers[name];")
  private static native String capturedHeader(XMLHttpRequest request, String name);

  @JSBody(
      params = {"request", "property"},
      script = "return request[property];")
  private static native boolean capturedBoolean(XMLHttpRequest request, String property);

  @JSBody(
      params = {"request"},
      script = "request.readyState=4;if(request.onreadystatechange)request.onreadystatechange();")
  private static native void setReadyStateForTest(XMLHttpRequest request);
}
