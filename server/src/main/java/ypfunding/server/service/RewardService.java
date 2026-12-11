package ypfunding.server.service;

import ypfunding.server.util.UserUtils;
import ypfunding.common.dto.ImageDTO;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.server.auth.LoginUser;
import ypfunding.server.exception.BusinessException;
import ypfunding.server.exception.PermissionDeniedException;
import ypfunding.server.persistence.TransactionManager;
import ypfunding.server.persistence.dao.ImageDAO;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.RewardsDAO;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/**
 * 리워드 등록·추가·수정 및 리워드 이미지 조회를 담당하는 서비스 (B 역할).
 * 모든 public 메서드는 첫 인자로 LoginUser를 받아 접근 권한과 프로젝트 상태를 검증한다.
 */
public class RewardService extends Service{

    private final ProjectsDAO projectsDAO;
    private final RewardsDAO rewardsDAO;
    private final ImageDAO imageDAO;

    public RewardService(
            TransactionManager transactionManager,
            ProjectsDAO projectsDAO,
            RewardsDAO rewardsDAO,
            ImageDAO imageDAO) {
        super(Objects.requireNonNull(transactionManager, "transactionManager must not be null."));
        this.projectsDAO = Objects.requireNonNull(projectsDAO, "projectsDAO must not be null.");
        this.rewardsDAO = Objects.requireNonNull(rewardsDAO, "rewardsDAO must not be null.");
        this.imageDAO = Objects.requireNonNull(imageDAO, "imageDAO must not be null.");
    }

    // =================================================================
    // 1. PUBLIC 비즈니스 메서드
    // =================================================================

    public List<RewardDTO> getRewardsByProject(LoginUser loginUser, long projectId) {
        requireLoginUser(loginUser);
        validateProjectId(projectId);

        return transactionManager.execute(conn -> {
            validateProjectViewAccess(conn, loginUser, projectId);
            return rewardsDAO.findByProjectId(conn, projectId);
        });
    }

    public ImageDTO getRewardImage(LoginUser loginUser, long rewardId) {
        requireLoginUser(loginUser);
        validateRewardId(rewardId);

        return transactionManager.execute(conn -> {
            RewardDTO reward = findRewardOrThrow(conn, rewardId);
            validateProjectViewAccess(conn, loginUser, reward.getProjectId());
            return imageDAO.findByRewardId(conn, rewardId);
        });
    }
    /**
     * 최종 구현 요구사항 2 수정 내용
     * 특정 리워드에 등록된 이미지를 조회하여 원본 디렉토리(sourceDir)와
     * 다른 로컬 디렉토리(targetDir)에 다운로드(파일 저장)하고 저장된 파일 경로를 반환한다.
     */

    // =================================================================
    // 4. 권한 및 입력값 검증 메서드 (Validation)
    // =================================================================

    private void requireLoginUser(LoginUser loginUser) {
        if (loginUser == null) {
            throw new PermissionDeniedException("로그인이 필요합니다.");
        }
    }

    private void validateProjectId(Long projectId) {
        if (projectId == null || projectId <= 0) {
            throw new BusinessException("올바르지 않은 프로젝트 ID입니다.");
        }
    }

    private void validateRewardId(Long rewardId) {
        if (rewardId == null || rewardId <= 0) {
            throw new BusinessException("올바르지 않은 리워드 ID입니다.");
        }
    }

    private void validateProjectViewPermission(LoginUser loginUser, ProjectDTO project) {
        if (project.getApprovalStatus() == ApprovalStatus.APPROVED || !UserUtils.checkNotAdmin(loginUser)) {
            return;
        }
        if (project.getUserId() != loginUser.userId()) {
            throw new PermissionDeniedException("승인되지 않은 프로젝트의 리워드는 조회할 수 없습니다.");
        }
    }

    // =================================================================
    // 5. 트랜잭션 내부 DB 작업 헬퍼 (Persistence Helpers)
    // =================================================================

    private RewardDTO findRewardOrThrow(Connection conn, long rewardId) throws SQLException {
        RewardDTO reward = rewardsDAO.findById(conn, rewardId);
        if (reward == null) {
            throw new BusinessException("존재하지 않는 리워드입니다.");
        }
        return reward;
    }

    private ProjectDTO findProjectOrThrow(Connection conn, long projectId) throws SQLException {
        ProjectDTO project = projectsDAO.findById(conn, projectId);
        if (project == null) {
            throw new BusinessException("소속 프로젝트를 찾을 수 없습니다.");
        }
        return project;
    }

    private void validateProjectViewAccess(Connection conn, LoginUser loginUser, long projectId) throws SQLException {
        ProjectDTO project = findProjectOrThrow(conn, projectId);
        validateProjectViewPermission(loginUser, project);
    }
}