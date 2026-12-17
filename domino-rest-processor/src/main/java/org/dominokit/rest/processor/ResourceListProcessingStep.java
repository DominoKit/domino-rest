/*
 * Copyright © 2018 The GWT Authors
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

import dominojackson.shaded.org.dominokit.domino.apt.commons.AbstractProcessingStep;
import dominojackson.shaded.org.dominokit.domino.apt.commons.ExceptionUtil;
import dominojackson.shaded.org.dominokit.domino.apt.commons.StepBuilder;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import org.dominokit.rest.shared.request.service.annotations.RequestFactory;
import org.dominokit.rest.shared.request.service.annotations.ResourceList;

/**
 * A processing step to generating factories for all {@link RequestFactory} listed in {@link
 * ResourceList}
 */
public class ResourceListProcessingStep extends AbstractProcessingStep {

  /**
   * Creates a new instance.
   *
   * @param processingEnv the {@link ProcessingEnvironment}
   */
  public ResourceListProcessingStep(ProcessingEnvironment processingEnv) {
    super(processingEnv);
  }

  /** A builder for {@link ResourceListProcessingStep}. */
  public static class Builder extends StepBuilder<ResourceListProcessingStep> {

    /**
     * @return a new {@link ResourceListProcessingStep} instance
     */
    public ResourceListProcessingStep build() {
      return new ResourceListProcessingStep(processingEnv);
    }
  }

  /**
   * Process and generate factories for {@code elementsByAnnotation}
   *
   * @param elementsByAnnotation the annotated elements
   */
  public void process(Set<? extends Element> elementsByAnnotation) {

    for (Element element : elementsByAnnotation) {
      try {
        generateFactory(element);
      } catch (Exception e) {
        ExceptionUtil.messageStackTrace(messager, e);
      }
    }
  }

  private void generateFactory(Element resourceListElement) {
    AnnotationMirror resourceListAnnotation =
        resourceListElement.getAnnotationMirrors().stream()
            .filter(
                annotationMirror ->
                    types.isSameType(
                        annotationMirror.getAnnotationType(),
                        elements.getTypeElement(ResourceList.class.getCanonicalName()).asType()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Missing @ResourceList annotation"));
    Map<? extends ExecutableElement, ? extends AnnotationValue> annotationValues =
        elements.getElementValuesWithDefaults(resourceListAnnotation);
    String serviceRoot = "";
    List<?> listedTypes = Collections.emptyList();
    for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry :
        annotationValues.entrySet()) {
      String memberName = entry.getKey().getSimpleName().toString();
      Object value = entry.getValue().getValue();
      if ("serviceRoot".equals(memberName)) {
        serviceRoot = (String) value;
      }
      if ("value".equals(memberName) && value instanceof List<?>) {
        listedTypes = (List<?>) value;
      }
    }
    String packageName = elements.getPackageOf(resourceListElement).getQualifiedName().toString();
    Set<TypeMirror> processedTypes = new LinkedHashSet<>();

    for (Object listedTypeValue : listedTypes) {
      generateFactoryForType(
          listedTypeValue,
          resourceListElement,
          resourceListAnnotation,
          serviceRoot,
          packageName,
          processedTypes);
    }
  }

  private void generateFactoryForType(
      Object listedTypeValue,
      Element resourceListElement,
      AnnotationMirror resourceListAnnotation,
      String serviceRoot,
      String packageName,
      Set<TypeMirror> processedTypes) {
    Element resourceElement = null;
    try {
      TypeMirror resourceType = getResourceType(listedTypeValue);
      if (resourceType == null || resourceType.getKind() == TypeKind.ERROR) {
        reportUnresolvedType(resourceListElement, resourceListAnnotation, resourceType);
        return;
      }
      if (!processedTypes.add(resourceType)) {
        return;
      }
      resourceElement = types.asElement(resourceType);
      if (resourceElement == null) {
        reportUnresolvedType(resourceListElement, resourceListAnnotation, resourceType);
        return;
      }

      writeSource(
          new RequestFactorySourceWriter(resourceElement, serviceRoot, processingEnv)
              .asTypeBuilder(),
          packageName);
    } catch (Exception e) {
      Element diagnosticElement = resourceElement == null ? resourceListElement : resourceElement;
      ExceptionUtil.messageStackTrace(messager, e, diagnosticElement);
    }
  }

  private TypeMirror getResourceType(Object listedTypeValue) {
    if (!(listedTypeValue instanceof AnnotationValue)) {
      return null;
    }
    Object value = ((AnnotationValue) listedTypeValue).getValue();
    return value instanceof TypeMirror ? (TypeMirror) value : null;
  }

  private void reportUnresolvedType(
      Element resourceListElement,
      AnnotationMirror resourceListAnnotation,
      TypeMirror resourceType) {
    String typeName = resourceType == null ? "<error>" : resourceType.toString();
    String message =
        "<error>".equals(typeName)
            ? "Cannot generate factory for an unresolved type in @ResourceList"
            : "Cannot generate factory for unresolved type " + typeName;
    messager.printMessage(
        Diagnostic.Kind.ERROR, message, resourceListElement, resourceListAnnotation);
  }
}
