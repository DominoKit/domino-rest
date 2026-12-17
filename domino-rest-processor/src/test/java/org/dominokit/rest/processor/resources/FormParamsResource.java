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
package org.dominokit.rest.processor.resources;

import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import org.dominokit.rest.processor.FormParamsBean;
import org.dominokit.rest.processor.TestResponse;

@Path("form-test")
public class FormParamsResource {

  @POST
  @Path("login")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse login(
      @FormParam("email") String email,
      @FormParam("password") String password,
      @FormParam("asuser") String asUser,
      @DefaultValue("guest") @FormParam("role") String role,
      @QueryParam("locale") String locale,
      @HeaderParam("X-Request-Id") String requestId) {
    return TestResponse.make()
        .addQueryParameter("email", email)
        .addQueryParameter("password", password)
        .addQueryParameter("asuser", asUser == null ? "<absent>" : asUser)
        .addQueryParameter("role", role)
        .addQueryParameter("locale", locale)
        .addQueryParameter("requestId", requestId);
  }

  @POST
  @Path("plain")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse plain(@FormParam("email") String email) {
    return TestResponse.make().addQueryParameter("email", email);
  }

  @POST
  @Path("ids")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse ids(@FormParam("id") List<Long> ids, @FormParam("count") int count) {
    List<String> values = new java.util.ArrayList<>();
    if (ids != null) {
      ids.forEach(value -> values.add(String.valueOf(value)));
    }
    return TestResponse.make()
        .addQueryParameter("id", values)
        .addQueryParameter("count", String.valueOf(count));
  }

  @POST
  @Path("tags")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse tags(@FormParam("tag") String[] tags) {
    return TestResponse.make()
        .addQueryParameter("tag", tags == null ? Collections.emptyList() : Arrays.asList(tags));
  }

  @POST
  @Path("sets")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse sets(
      @FormParam("item") Set<String> items, @FormParam("sorted") SortedSet<String> sortedItems) {
    return TestResponse.make()
        .addQueryParameter("item", items == null ? Collections.emptySet() : items)
        .addQueryParameter(
            "sorted", sortedItems == null ? Collections.emptySortedSet() : sortedItems);
  }

  @POST
  @Path("bean-form")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  public TestResponse beanForm(@BeanParam FormParamsBean params) {
    return TestResponse.make()
        .addQueryParameter("accountId", params.accountId)
        .addQueryParameter("locale", params.locale)
        .addQueryParameter("trace", params.trace);
  }
}
