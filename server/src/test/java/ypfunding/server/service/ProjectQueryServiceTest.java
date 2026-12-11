package ypfunding.server.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ypfunding.common.type.UserType;
import ypfunding.server.auth.LoginUser;
import ypfunding.server.exception.PermissionDeniedException;
import ypfunding.server.support.DbTestBase;
import ypfunding.server.support.TestData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectQueryServiceTest extends DbTestBase {

    private LoginUser user(String loginId, UserType type) {
        long id = tx.execute(conn -> TestData.insertUser(conn, loginId, type, clock.now()));
        return new LoginUser(id, type);
    }

    @Test
    @DisplayName("관리자 전용 조회를 다른 역할이 요청하면 권한 없음 예외가 난다")
    void adminOnlyQueryRejectsOtherRoles() {
        LoginUser supporter = user("sup", UserType.SUPPORTER);
        ProjectQueryService service = context.getProjectQueryService();

        PermissionDeniedException e = assertThrows(PermissionDeniedException.class,
                () -> service.getAllPendingProjects(supporter));
        assertEquals("관리자만 사용할 수 있는 기능입니다.", e.getMessage());
    }

    @Test
    @DisplayName("메이커 전용 조회를 관리자가 요청해도 권한 없음 예외가 난다")
    void makerOnlyQueryRejectsAdmin() {
        LoginUser admin = user("admin", UserType.ADMIN);
        ProjectQueryService service = context.getProjectQueryService();

        PermissionDeniedException e = assertThrows(PermissionDeniedException.class,
                () -> service.getMyProjects(admin, null, null));
        assertEquals("메이커만 사용할 수 있는 기능입니다.", e.getMessage());
    }

    @Test
    @DisplayName("권한이 맞으면 목록을 돌려준다")
    void allowedRoleGetsList() {
        LoginUser admin = user("admin", UserType.ADMIN);

        assertTrue(context.getProjectQueryService().getAllPendingProjects(admin).isEmpty());
    }
}
