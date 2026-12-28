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
import static java.util.Objects.nonNull;

import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.dominokit.domino.api.shared.extension.ContextAggregator;
import org.dominokit.rest.shared.MultipartForm;
import org.dominokit.rest.shared.Response;
import org.dominokit.rest.shared.RestfulRequest;
import org.dominokit.rest.shared.UrlEncodedForm;

/**
 * The default request rest sender.
 *
 * <p>This will send the request in the following steps:
 *
 * <ul>
 *   <li>Normalizes the url to replace the expressions
 *   <li>Calling the interceptors
 *   <li>Use the writer to write the body if needed
 *   <li>Send the request
 * </ul>
 *
 * @param <R> the request type
 * @param <S> the response type
 * @see ServerRequest
 * @see ServerRequestCallBack
 * @see RequestInterceptor
 */
public class RequestSender<R, S> implements RequestRestSender<R, S> {

  private static final Logger LOGGER = Logger.getLogger(RequestSender.class.getName());

  private final List<String> SEND_BODY_METHODS = Arrays.asList("POST", "PUT", "PATCH");

  /** {@inheritDoc} */
  @Override
  public void send(ServerRequest<R, S> request, ServerRequestCallBack callBack) {
    List<RequestInterceptor> interceptors =
        DominoRestContext.make().getConfig().getRequestInterceptors();

    if (nonNull(interceptors) && !interceptors.isEmpty()) {
      List<InterceptorRequestWait> interceptorsWaitList =
          interceptors.stream().map(InterceptorRequestWait::new).collect(Collectors.toList());
      ContextAggregator.waitFor(interceptorsWaitList)
          .onReady(() -> onAfterInterception(request, callBack));
      interceptorsWaitList.forEach(
          interceptorWait ->
              interceptorWait.getInterceptor().interceptRequest(request, interceptorWait));
    } else {
      onAfterInterception(request, callBack);
    }
  }

  private void onAfterInterception(ServerRequest<R, S> request, ServerRequestCallBack callBack) {
    final int[] retriesCounter = new int[] {0};
    try {
      request.normalizeUrl();
    } catch (RuntimeException e) {
      // e.g. PathParameterMissingException: report it to the caller instead of losing it
      fail(request, callBack, e);
      return;
    }
    RestfulRequest restfulRequest =
        RestfulRequest.request(request.getUrl(), request.getHttpMethod().toUpperCase());
    request.setHttpRequest(restfulRequest);
    if (!request.isAborted()) {
      restfulRequest
          .putHeaders(request.headers())
          .onSuccess(
              response -> {
                handleResponse(request, callBack, response);
              })
          .onError(
              throwable -> {
                handleError(request, callBack, retriesCounter, restfulRequest, throwable);
              });

      if (nonNull(request.getResponseType())) {
        restfulRequest.setResponseType(request.getResponseType());
      }

      setTimeout(request, restfulRequest);
      setWithCredentials(request, restfulRequest);
      doSendRequest(request, callBack, restfulRequest);
    }
  }

  private void handleError(
      ServerRequest<R, S> request,
      ServerRequestCallBack callBack,
      int[] retriesCounter,
      RestfulRequest restfulRequest,
      Throwable throwable) {
    if (throwable instanceof RequestTimeoutException
        && retriesCounter[0] < request.getMaxRetries()) {
      retriesCounter[0]++;
      LOGGER.info("Retrying request : " + retriesCounter[0]);
      doSendRequest(request, callBack, restfulRequest);
    } else {
      fail(request, callBack, throwable);
    }
  }

  private void fail(ServerRequest<R, S> request, ServerRequestCallBack callBack, Throwable error) {
    FailedResponseBean failedResponse = new FailedResponseBean(error);
    LOGGER.log(Level.SEVERE, "Failed to execute request : ", failedResponse.getThrowable());
    onBeforeFailed(request, failedResponse);
    callBack.onFailure(failedResponse);
  }

  private void handleResponse(
      ServerRequest<R, S> request, ServerRequestCallBack callBack, Response response) {
    if (Arrays.stream(request.getSuccessCodes())
        .anyMatch(code -> code.equals(response.getStatusCode()))) {
      S result;
      try {
        result = readResponse(request, response);
      } catch (RuntimeException e) {
        // the response could not be read: fail the request, keeping status, body and headers
        FailedResponseBean failedResponse = new FailedResponseBean(request, response);
        failedResponse.setThrowable(e);
        LOGGER.log(Level.SEVERE, "Failed to read response : ", e);
        onBeforeFailed(request, failedResponse);
        callBack.onFailure(failedResponse);
        return;
      }
      response.setBean(result);
      onBeforeSuccess(request, response);
      callBack.onSuccess(result);
    } else {
      FailedResponseBean failedResponse = new FailedResponseBean(request, response);
      onBeforeFailed(request, failedResponse);
      callBack.onFailure(failedResponse);
    }
  }

  private S readResponse(ServerRequest<R, S> request, Response response) {
    int statusCode = response.getStatusCode();
    if (statusCode == 204) {
      if (isNull(response.getBodyAsString()) || response.getBodyAsString().isEmpty()) {
        return null;
      }
    }
    return request.getResponseReader().read(response);
  }

  private void onBeforeSuccess(ServerRequest<R, S> request, Response response) {
    DominoRestContext.make()
        .getConfig()
        .getResponseInterceptors()
        .forEach(
            responseInterceptor -> responseInterceptor.onBeforeSuccessCallback(request, response));
  }

  private void onBeforeFailed(ServerRequest<R, S> request, FailedResponseBean failedResponse) {
    DominoRestContext.make()
        .getConfig()
        .getResponseInterceptors()
        .forEach(
            responseInterceptor ->
                responseInterceptor.onBeforeFailedCallback(request, failedResponse));
  }

  private void setTimeout(ServerRequest<R, S> request, RestfulRequest restfulRequest) {
    if (request.getTimeout() > 0) {
      restfulRequest.timeout(request.getTimeout());
    }
  }

  private void setWithCredentials(ServerRequest<R, S> request, RestfulRequest restfulRequest) {
    if (request.getWithCredentialsRequest().isPresent()) {
      restfulRequest.setWithCredentials(
          request.getWithCredentialsRequest().get().isWithCredentials());
    }
  }

  private void doSendRequest(
      ServerRequest<R, S> request, ServerRequestCallBack callBack, RestfulRequest restfulRequest) {
    if (SEND_BODY_METHODS.contains(request.getHttpMethod().toUpperCase())
        && !request.isVoidRequest()) {
      if (request.isMultipartForm()) {
        restfulRequest.sendMultipartForm((MultipartForm) request.requestBean());
      } else if (request.requestBean() instanceof UrlEncodedForm) {
        restfulRequest.sendUrlEncodedForm((UrlEncodedForm) request.requestBean());
      } else {
        String body;
        try {
          body = request.getRequestWriter().write(request.requestBean());
        } catch (RuntimeException e) {
          // the request body could not be written: report it to the caller instead of losing it
          fail(request, callBack, e);
          return;
        }
        restfulRequest.send(body);
      }
    } else {
      restfulRequest.send();
    }
  }
}
