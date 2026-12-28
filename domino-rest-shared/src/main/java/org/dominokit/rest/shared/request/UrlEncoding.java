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
package org.dominokit.rest.shared.request;

import static java.util.Objects.isNull;

import java.nio.charset.StandardCharsets;

/**
 * Percent-encoding of parameter values put into a URL.
 *
 * <p>Characters are encoded as UTF-8 bytes, so a value can safely carry reserved characters and
 * non-ASCII text. A space becomes {@code %20}, which servers decode both in the path and in the
 * query.
 *
 * <p>Pure Java, works on the JVM, in GWT and in J2CL.
 */
public final class UrlEncoding {

  private static final char[] HEX = "0123456789ABCDEF".toCharArray();

  /** RFC 3986 sub-delims, ':' and '@' are valid in a path segment; ';' starts matrix params. */
  private static final String PATH_SAFE = "!$&'()*+,=:@";

  private UrlEncoding() {}

  /**
   * Encodes a value for a query or matrix parameter: everything except the RFC 3986 unreserved
   * characters ({@code A-Z a-z 0-9 - . _ ~}) is encoded.
   *
   * @param value the raw value, may be null
   * @return the encoded value, or null when the value is null
   */
  public static String encode(String value) {
    return encode(value, false);
  }

  /**
   * Encodes a value for a path parameter. Like {@link #encode(String)}, but keeps the characters
   * that are valid in a path segment as they are ({@code ! $ & ' ( ) * + , = : @}): JAX-RS servers
   * match {@code {name: regex}} templates against the encoded path, so e.g. an e-mail must keep its
   * {@code @}. {@code / ? # ; %} are still encoded.
   *
   * @param value the raw value, may be null
   * @return the encoded value, or null when the value is null
   */
  public static String encodePathSegment(String value) {
    return encode(value, true);
  }

  private static String encode(String value, boolean pathSegment) {
    if (isNull(value) || value.isEmpty()) {
      return value;
    }
    StringBuilder out = null;
    for (int i = 0; i < value.length(); i++) {
      if (!isSafe(value.charAt(i), pathSegment)) {
        out = new StringBuilder(value.length() + 16);
        out.append(value, 0, i);
        appendEncoded(out, value.substring(i), pathSegment);
        break;
      }
    }
    return isNull(out) ? value : out.toString();
  }

  private static void appendEncoded(StringBuilder out, String value, boolean pathSegment) {
    byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
    for (byte b : bytes) {
      char c = (char) (b & 0xFF);
      if (isSafe(c, pathSegment)) {
        out.append(c);
      } else {
        out.append('%').append(HEX[(b >> 4) & 0x0F]).append(HEX[b & 0x0F]);
      }
    }
  }

  private static boolean isSafe(char c, boolean pathSegment) {
    return isUnreserved(c) || (pathSegment && PATH_SAFE.indexOf(c) >= 0);
  }

  private static boolean isUnreserved(char c) {
    return (c >= 'A' && c <= 'Z')
        || (c >= 'a' && c <= 'z')
        || (c >= '0' && c <= '9')
        || c == '-'
        || c == '.'
        || c == '_'
        || c == '~';
  }
}
