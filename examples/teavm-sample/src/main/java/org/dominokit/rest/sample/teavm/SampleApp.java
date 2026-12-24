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
package org.dominokit.rest.sample.teavm;

import org.dominokit.jackson.teavm.TeaVMJackson;
import org.dominokit.rest.TeaVMRest;
import org.teavm.jso.dom.html.HTMLDocument;

public final class SampleApp {

  private SampleApp() {}

  public static void main(String[] args) {
    TeaVMJackson.install();
    TeaVMRest.initDefaults().setDefaultServiceRoot("https://jsonplaceholder.typicode.com");

    HTMLDocument.current()
        .getElementById("output")
        .setTextContent("Loading a generated REST request…");
    TodoResourceFactory.INSTANCE
        .getTodo()
        .onSuccess(
            todo ->
                HTMLDocument.current()
                    .getElementById("output")
                    .setTextContent(
                        "TeaVM REST request succeeded\n"
                            + "Todo id: "
                            + todo.id
                            + "\nTitle: "
                            + todo.title
                            + "\nCompleted: "
                            + todo.completed))
        .onFailed(
            failure ->
                HTMLDocument.current()
                    .getElementById("output")
                    .setTextContent("Request failed: " + failure.getThrowable()))
        .send();
  }
}
