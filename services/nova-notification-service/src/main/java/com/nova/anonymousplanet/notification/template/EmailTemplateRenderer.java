package com.nova.anonymousplanet.notification.template;

import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.notification.configuration.EmailConfiguration;
import com.nova.anonymousplanet.notification.configuration.EmailProperties;
import com.nova.anonymousplanet.notification.exception.NotificationErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateEngineException;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.template
 * fileName : EmailTemplateRenderer
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 템플릿 파일에 값을 채워 메일 제목과 본문을 만든다.
 * 서버의 템플릿 폴더(external-template-path)를 먼저 찾고, 없으면 프로젝트에 포함된 기본 템플릿을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class EmailTemplateRenderer {

    // 다른 폴더의 파일을 읽지 못하도록 소문자·숫자·하이픈과 폴더 구분자(/)만 허용한다 ("..", 절대 경로 차단)
    private static final Pattern PATH_PATTERN = Pattern.compile("[a-z0-9-]+(/[a-z0-9-]+)*");
    private static final Pattern TITLE_PATTERN =
            Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final SpringTemplateEngine thymeleafTemplateEngine;
    private final EmailProperties emailProperties;

    public RenderedEmail render(String templatePath, Map<String, Object> variables) {
        if (templatePath == null || !PATH_PATTERN.matcher(templatePath).matches()) {
            throw new BadRequestException(NotificationErrorCode.INVALID_TEMPLATE_PATH).messageArgs(templatePath);
        }
        if (!exists(templatePath)) {
            throw new NotFoundException(NotificationErrorCode.TEMPLATE_NOT_FOUND).messageArgs(templatePath);
        }

        String html;
        try {
            Context context = new Context();
            if (variables != null) {
                context.setVariables(variables);
            }
            html = thymeleafTemplateEngine.process(templatePath, context);
        } catch (TemplateEngineException e) {
            throw new ServerException(NotificationErrorCode.TEMPLATE_RENDER_FAILED, e).messageArgs(templatePath);
        }
        return new RenderedEmail(extractSubject(templatePath, html), html);
    }

    private boolean exists(String templatePath) {
        String fileName = templatePath + emailProperties.getSuffix();
        String externalPath = emailProperties.getExternalTemplatePath();
        return (StringUtils.hasText(externalPath) && Files.isRegularFile(Path.of(externalPath, fileName)))
                || new ClassPathResource(EmailConfiguration.CLASSPATH_TEMPLATE_PREFIX + fileName).exists();
    }

    private String extractSubject(String templatePath, String html) {
        Matcher matcher = TITLE_PATTERN.matcher(html);
        // 줄바꿈은 공백으로 바꾼다 (메일 헤더에 줄바꿈이 들어가지 않게)
        String subject = matcher.find() ? HtmlUtils.htmlUnescape(matcher.group(1)).replaceAll("\\s+", " ").trim() : "";
        if (subject.isEmpty()) {
            throw new ServerException(NotificationErrorCode.TEMPLATE_RENDER_FAILED)
                    .messageArgs(templatePath)
                    .logContext("reason", "메일 제목으로 쓸 <title>이 없거나 비어 있음");
        }
        return subject;
    }
}
