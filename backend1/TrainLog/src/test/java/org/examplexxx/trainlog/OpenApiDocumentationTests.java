package org.examplexxx.trainlog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDocumentationTests {

    /** 阻止旧版 Swagger 注解与 Jakarta 版同名类同时进入运行时。 */
    @Test
    void swaggerAnnotationsMatchSpringdoc() throws Exception {
        var resources = Collections.list(RequestBody.class.getClassLoader()
                .getResources("io/swagger/v3/oas/annotations/parameters/RequestBody.class"));
        assertEquals(1, resources.size(), resources.toString());
        assertEquals(String.class, RequestBody.class.getMethod("ref").getReturnType());
    }

    /** 新增接口时，避免 Swagger 再次只显示英文类名和请求路径。 */
    @Test
    void everyControllerAndOperationHasChineseDocumentation() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        var controllers = scanner.findCandidateComponents("org.examplexxx.trainlog.controller");
        assertFalse(controllers.isEmpty());
        for (var bean : controllers) {
            var type = Class.forName(bean.getBeanClassName());
            var tag = type.getAnnotation(Tag.class);
            assertNotNull(tag, type.getName());
            assertTrue(containsChinese(tag.name()), type.getName());
            for (var method : type.getDeclaredMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    continue;
                }
                var operation = method.getAnnotation(Operation.class);
                assertNotNull(operation, method.toString());
                assertTrue(containsChinese(operation.summary()), method.toString());
                assertTrue(containsChinese(operation.description()), method.toString());
            }
        }
    }

    private static boolean containsChinese(String value) {
        return value.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN);
    }
}
