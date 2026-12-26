package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.AdminTodoDto;
import com.nova.anonymousplanet.auth.member.service.AdminTodoService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminTodoController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 할 일 개수 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 할 일", description = "관리자 홈에 보여 줄, 지금 처리할 일의 개수")
@RestController
@RequestMapping("/v1/admin/todos")
@RequiredArgsConstructor
public class AdminTodoController {

    private final AdminTodoService adminTodoService;

    @Operation(summary = "할 일 개수 조회",
            description = "검토·확인을 기다리는 신고, 가입 승인 대기, 영구 정지 검토, 답변하지 않은 문의의 개수. 회원 정보는 없다. 매니저 이상. 2차 확인할 신고는 관리자 이상, 영구 정지 검토는 최고관리자에게만 있고 나머지에게는 항목이 없다.")
    @AdminActivity(code = "TODO_VIEW", name = "할 일 개수 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<AdminTodoDto.TodoResponse>> getTodos() {
        return ResponseEntity.ok(NovaResponse.success(adminTodoService.getTodos(UserContext.getUserInfo())));
    }
}
