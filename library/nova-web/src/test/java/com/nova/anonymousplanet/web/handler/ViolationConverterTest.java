package com.nova.anonymousplanet.web.handler;

import com.nova.anonymousplanet.core.model.response.NovaErrorResponse.Violation;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * ViolationConverter: 검증 오류를 응답용 Violation 목록으로 변환하는 동작 검사
 */
class ViolationConverterTest {

    record SignupRequest(@NotBlank(message = "닉네임은 필수입니다.") String nickname) {
    }

    @Test
    @DisplayName("BindingResult의 필드 오류는 필드명, 객체 오류는 객체명으로 변환한다")
    void fromBindingResult() {
        BindingResult bindingResult = new BeanPropertyBindingResult(new SignupRequest(""), "signupRequest");
        bindingResult.rejectValue("nickname", "NotBlank", "닉네임은 필수입니다.");
        bindingResult.reject("PasswordMatch", "비밀번호가 일치하지 않습니다.");

        List<Violation> violations = ViolationConverter.from(bindingResult);

        assertEquals(List.of(
                new Violation("nickname", "닉네임은 필수입니다."),
                new Violation("signupRequest", "비밀번호가 일치하지 않습니다.")
        ), violations);
    }

    @Test
    @DisplayName("ConstraintViolation은 프로퍼티 경로의 마지막 이름을 필드명으로 사용한다")
    void fromConstraintViolations() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        Set<ConstraintViolation<SignupRequest>> constraintViolations = validator.validate(new SignupRequest(" "));

        assertEquals(List.of(new Violation("nickname", "닉네임은 필수입니다.")), ViolationConverter.from(constraintViolations));
    }

    @Test
    @DisplayName("null 입력은 빈 목록을 반환한다")
    void nullInputReturnsEmpty() {
        assertEquals(List.of(), ViolationConverter.from((BindingResult) null));
        assertEquals(List.of(), ViolationConverter.from((Set<ConstraintViolation<?>>) null));
    }
}
