package com.depositcock.common;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;

import static org.assertj.core.api.Assertions.assertThat;

/** 입력값 검사 어노테이션의 message 가 ErrorCode 이름인지 (틀리면 화면에 엉뚱한 문구가 나감) */
class ErrorCodeNamesTest {

    @Test
    void validationMessagesAreErrorCodes() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(org.springframework.beans.factory.annotation.AnnotatedBeanDefinition d) {
                return true;
            }
        };
        scanner.addIncludeFilter(new RegexPatternTypeFilter(java.util.regex.Pattern.compile(".*")));
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (BeanDefinition d : scanner.findCandidateComponents("com.depositcock")) {
            Class<?> type = Class.forName(d.getBeanClassName());
            if (!type.isRecord()) {
                continue;
            }
            for (RecordComponent rc : type.getRecordComponents()) {
                for (String message : messages(rc.getAccessor(), rc.getAnnotatedType())) {
                    checked++;
                    if (ErrorCode.fromName(message) == ErrorCode.INVALID_INPUT && !"INVALID_INPUT".equals(message)) {
                        wrong.add(type.getSimpleName() + "." + rc.getName() + " → " + message);
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(20);
        assertThat(wrong).isEmpty();
    }

    private static List<String> messages(AnnotatedElement accessor, AnnotatedType type) throws Exception {
        List<String> found = new ArrayList<>();
        List<Annotation> annotations = new ArrayList<>(List.of(type.getAnnotations()));
        if (type instanceof AnnotatedParameterizedType p) {
            for (AnnotatedType arg : p.getAnnotatedActualTypeArguments()) {
                annotations.addAll(List.of(arg.getAnnotations()));
            }
        }
        for (Annotation a : annotations) {
            if (!a.annotationType().getPackageName().startsWith("jakarta.validation.constraints")) {
                continue;
            }
            Method message = a.annotationType().getMethod("message");
            String value = (String) message.invoke(a);
            if (!value.startsWith("{")) {
                found.add(value);
            }
        }
        return found;
    }
}
