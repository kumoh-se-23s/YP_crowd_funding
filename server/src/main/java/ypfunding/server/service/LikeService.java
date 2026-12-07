package ypfunding.server.service;

import ypfunding.common.dto.LikeDTO;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.type.UserType;
import ypfunding.server.auth.LoginUser;
import ypfunding.server.exception.BusinessException;
import ypfunding.server.exception.PermissionDeniedException;
import ypfunding.server.persistence.TransactionManager;
import ypfunding.server.persistence.dao.LikesDAO;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.util.ProjectStatusUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;


public class LikeService extends Service{
    private final LikesDAO likesDAO;
    private final ProjectsDAO projectsDAO;
    private final Clock clock;

    public LikeService(TransactionManager transactionManager, LikesDAO likesDAO, ProjectsDAO projectsDAO, Clock clock) {
        super(transactionManager);
        this.likesDAO = likesDAO;
        this.projectsDAO = projectsDAO;
        this.clock = clock;
    }

    // =================================================================
    // 좋아요 토글 형식으로 처리
    // =================================================================

    // 실행 후 상태를 true or false로 알림

    public boolean toggle(LoginUser user, long projectId){
        requireSupporter(user, "서포터만 좋아요를 누를 수 있습니다.");
        LocalDateTime now = LocalDateTime.now(clock);

        return transactionManager.execute(conn ->{
            requireOngoingProject(conn, projectId, now);

            if(likesDAO.delete(conn, user.userId(), projectId) == 1)
                return false;
            likesDAO.insert(conn, newLike(user.userId(), projectId));
            return true;
        });
    }

    // 상세 화면용: 좋아요 수와, 서포터 본인이 눌렀는지를 채운다
    public void fillLikeInfo(LoginUser user, ProjectDetailDTO detail) {
        long projectId = detail.getProject().getProjectId();
        transactionManager.execute(conn -> {
            detail.setLikeCount(likesDAO.getLikeCount(conn, projectId));
            detail.setLiked(user != null && user.userType() == UserType.SUPPORTER
                    && likesDAO.exists(conn, user.userId(), projectId));
            return null;
        });
    }

    private static void requireSupporter(LoginUser user, String message) {
        if (user.userType() != UserType.SUPPORTER) {
            throw new PermissionDeniedException(message);
        }
    }

    private void requireOngoingProject(Connection conn, long projectId, LocalDateTime now) throws SQLException {
        ProjectDTO project = projectsDAO.findById(conn, projectId);
        if (project == null) {
            throw new BusinessException("존재하지 않는 프로젝트입니다.");
        }
        if (!ProjectStatusUtil.isOngoing(project, now)) {
            throw new BusinessException("진행 중인 프로젝트에만 좋아요를 누를 수 있습니다.");
        }
    }

    private static LikeDTO newLike(long userId, long projectId) {
        LikeDTO like = new LikeDTO();
        like.setUserId(userId);
        like.setProjectId(projectId);
        return like;
    }
}
