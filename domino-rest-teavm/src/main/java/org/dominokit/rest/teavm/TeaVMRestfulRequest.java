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

import java.util.LinkedHashMap;
import java.util.Map;
import org.dominokit.rest.shared.BaseRestfulRequest;
import org.dominokit.rest.shared.MultipartForm;
import org.dominokit.rest.shared.RestfulRequest;
import org.dominokit.rest.shared.UrlEncodedForm;
import org.teavm.jso.JSBody;
import org.teavm.jso.ajax.FormData;
import org.teavm.jso.ajax.XMLHttpRequest;
import org.teavm.jso.browser.TimerHandler;
import org.teavm.jso.browser.Window;
import org.teavm.jso.file.Blob;

/** Browser HTTP request implementation used by the TeaVM adapter. */
public class TeaVMRestfulRequest extends BaseRestfulRequest {

  private static final String CONTENT_TYPE = "Content-Type";
  private final XMLHttpRequest request;
  private final Map<String, String> headers = new LinkedHashMap<>();
  private boolean completed;
  private boolean aborted;
  private int timeoutId = -1;

  public TeaVMRestfulRequest(String uri, String method) {
    this(uri, method, new XMLHttpRequest());
  }

  TeaVMRestfulRequest(String uri, String method, XMLHttpRequest request) {
    super(uri, method);
    this.request = request;
  }

  @Override
  public RestfulRequest putHeader(String key, String value) {
    headers.put(key, value);
    return this;
  }

  @Override
  public RestfulRequest putHeaders(Map<String, String> headers) {
    if (headers != null) {
      headers.forEach(this::putHeader);
    }
    return this;
  }

  @Override
  public Map<String, String> getHeaders() {
    return new LinkedHashMap<>(headers);
  }

  @Override
  public void sendForm(Map<String, String> formData) {
    sendUrlEncodedForm(UrlEncodedForm.fromMap(formData));
  }

  @Override
  public void sendUrlEncodedForm(UrlEncodedForm form) {
    setContentType("application/x-www-form-urlencoded");
    StringBuilder body = new StringBuilder();
    if (form != null) {
      for (UrlEncodedForm.Field field : form.getFields()) {
        if (body.length() > 0) {
          body.append('&');
        }
        body.append(encodeFormComponent(field.name()));
        body.append('=');
        body.append(encodeFormComponent(field.value()));
      }
    }
    send(body.toString());
  }

  @Override
  public void sendJson(String json) {
    setContentType("application/json");
    send(json);
  }

  @Override
  public void sendMultipartForm(MultipartForm multipartForm) {
    FormData formData = new FormData();
    for (MultipartForm.TextMultipart part : multipartForm.getTextMultiParts()) {
      String value = part.value();
      if (part.fileName().isPresent()) {
        formData.append(part.name(), value, part.fileName().get());
      } else {
        formData.append(part.name(), value);
      }
    }
    for (MultipartForm.FileMultipart part : multipartForm.getFileMultiParts()) {
      Blob blob = createBlob(part.value(), part.contentType());
      if (part.fileName().isPresent()) {
        formData.append(part.name(), blob, part.fileName().get());
      } else {
        formData.append(part.name(), blob);
      }
    }
    sendRequest(formData);
  }

  @Override
  public void send(String data) {
    sendRequest(data);
  }

  @Override
  public void send() {
    sendRequest(null);
  }

  @Override
  public void abort() {
    aborted = true;
    clearTimeout();
    request.setOnReadyStateChange(() -> {});
    request.abort();
  }

  @Override
  public void setWithCredentials(boolean withCredentials) {
    setWithCredentials(request, withCredentials);
  }

  @Override
  public RestfulRequest setResponseType(String responseType) {
    request.setResponseType(responseType);
    return this;
  }

  private void sendRequest(Object body) {
    completed = false;
    request.open(getMethod(), getUri());
    for (Map.Entry<String, String> header : headers.entrySet()) {
      request.setRequestHeader(header.getKey(), header.getValue());
    }
    request.setOnReadyStateChange(
        () -> {
          if (request.getReadyState() == XMLHttpRequest.DONE && !completed && !aborted) {
            completed = true;
            clearTimeout();
            if (request.getStatus() == 0) {
              errorHandler.onError(new IllegalStateException("Browser request failed"));
            } else {
              successHandler.onResponseReceived(new TeaVMResponse(request));
            }
          }
        });
    if (getTimeout() > 0) {
      timeoutId = Window.setTimeout((TimerHandler) this::handleTimeout, getTimeout());
    }
    if (body == null) {
      request.send();
    } else if (body instanceof FormData) {
      request.send((FormData) body);
    } else {
      request.send((String) body);
    }
  }

  void handleTimeout() {
    if (!completed && !aborted) {
      timeoutId = -1;
      completed = true;
      request.setOnReadyStateChange(() -> {});
      request.abort();
      errorHandler.onError(new org.dominokit.rest.shared.request.RequestTimeoutException());
    }
  }

  private void fail(Throwable error) {
    if (!completed && !aborted) {
      completed = true;
      clearTimeout();
      errorHandler.onError(error);
    }
  }

  private void clearTimeout() {
    if (timeoutId >= 0) {
      Window.clearTimeout(timeoutId);
      timeoutId = -1;
    }
  }

  private void setContentType(String contentType) {
    headers.keySet().removeIf(CONTENT_TYPE::equalsIgnoreCase);
    headers.put(CONTENT_TYPE, contentType);
  }

  @JSBody(
      params = {"value"},
      script =
          "return encodeURIComponent(value).replace(/%20/g, '+').replace(/!/g, '%21').replace(/'/g, '%27').replace(/\\(/g, '%28').replace(/\\)/g, '%29').replace(/~/g, '%7E');")
  private static native String encodeFormComponent(String value);

  @JSBody(
      params = {"bytes", "contentType"},
      script =
          "return new Blob([new Uint8Array(bytes)], {type: contentType || 'application/octet-stream'});")
  private static native Blob createBlob(byte[] bytes, String contentType);

  @JSBody(
      params = {"request", "value"},
      script = "request.withCredentials = value;")
  private static native void setWithCredentials(XMLHttpRequest request, boolean value);
}
