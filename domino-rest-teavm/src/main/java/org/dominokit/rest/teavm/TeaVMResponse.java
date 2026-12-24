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

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.dominokit.rest.shared.Response;
import org.teavm.jso.ajax.XMLHttpRequest;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.typedarrays.Int8Array;

/** HTTP response backed by a TeaVM browser request. */
public class TeaVMResponse implements Response {

  private final XMLHttpRequest request;
  private Object bean;

  public TeaVMResponse(XMLHttpRequest request) {
    this.request = request;
  }

  @Override
  public List<String> getHeader(String header) {
    String value = request.getResponseHeader(header);
    return value == null ? Collections.emptyList() : Collections.singletonList(value);
  }

  @Override
  public Map<String, List<String>> getHeaders() {
    Map<String, List<String>> headers = new LinkedHashMap<>();
    String raw = request.getAllResponseHeaders();
    if (raw == null || raw.isEmpty()) {
      return headers;
    }
    for (String line : raw.split("\\r?\\n")) {
      int separator = line.indexOf(':');
      if (separator > 0) {
        String name = line.substring(0, separator).trim();
        String value = line.substring(separator + 1).trim();
        headers.computeIfAbsent(name, ignored -> new ArrayList<>()).add(value);
      }
    }
    return headers;
  }

  @Override
  public int getStatusCode() {
    return request.getStatus();
  }

  @Override
  public String getStatusText() {
    return request.getStatusText();
  }

  @Override
  public String getBodyAsString() {
    if ("arraybuffer".equalsIgnoreCase(request.getResponseType())) {
      return new String(getBodyAsBytes(), UTF_8);
    }
    return request.getResponseText();
  }

  @Override
  public byte[] getBodyAsBytes() {
    if ("arraybuffer".equalsIgnoreCase(request.getResponseType())) {
      ArrayBuffer buffer = (ArrayBuffer) request.getResponse();
      Int8Array view = new Int8Array(buffer);
      byte[] result = new byte[view.getLength()];
      for (int index = 0; index < result.length; index++) {
        result[index] = view.get(index);
      }
      return result;
    }
    return getBodyAsString().getBytes(UTF_8);
  }

  @Override
  public Optional<Object> getBean() {
    return Optional.ofNullable(bean);
  }

  @Override
  public void setBean(Object bean) {
    if (this.bean != null) {
      throw new IllegalStateException("The response bean has already been set");
    }
    this.bean = bean;
  }
}
