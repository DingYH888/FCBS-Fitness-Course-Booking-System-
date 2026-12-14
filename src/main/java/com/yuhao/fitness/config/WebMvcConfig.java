package com.yuhao.fitness.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Web MVC 配置：上传图片的静态资源映射 + 表单时间字符串转换器。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /** 兼容 <input type="datetime-local"> 与手写文本两种提交格式 */
    private static final List<DateTimeFormatter> DATE_TIME_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    );

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // classpath 位置用于打包内置资源；file 位置让后台上传的头像无需重启即可访问
        registry.addResourceHandler("/upload/**")
                .addResourceLocations("classpath:/static/upload/",
                        "file:./src/main/resources/static/upload/");
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new StringToLocalDateTimeConverter());
        registry.addConverter(new StringToLocalDateConverter());
    }

    /**
     * String → LocalDateTime，空串按 null 处理。
     */
    public static class StringToLocalDateTimeConverter implements Converter<String, LocalDateTime> {

        @Override
        public LocalDateTime convert(String source) {
            String value = source == null ? "" : source.trim();
            if (value.isEmpty()) {
                return null;
            }
            for (DateTimeFormatter formatter : DATE_TIME_FORMATTERS) {
                try {
                    return LocalDateTime.parse(value, formatter);
                } catch (DateTimeParseException ignored) {
                    // 尝试下一种格式
                }
            }
            throw new IllegalArgumentException("时间格式不正确，应为 yyyy-MM-dd HH:mm：" + source);
        }
    }

    /**
     * String → LocalDate，空串按 null 处理。
     */
    public static class StringToLocalDateConverter implements Converter<String, LocalDate> {

        @Override
        public LocalDate convert(String source) {
            String value = source == null ? "" : source.trim();
            if (value.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(value, DATE_FORMATTER);
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("日期格式不正确，应为 yyyy-MM-dd：" + source);
            }
        }
    }
}
