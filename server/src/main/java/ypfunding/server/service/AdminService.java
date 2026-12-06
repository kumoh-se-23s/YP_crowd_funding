package ypfunding.server.service;

import ypfunding.common.dto.RejectDTO;
import ypfunding.common.dto.UserDTO;
import ypfunding.common.notifications.PermissionDeniedNotification;
import ypfunding.common.util.DateTimeUtil;
import ypfunding.server.auth.LoginUser;
import ypfunding.server.exception.BusinessException;
import ypfunding.server.persistence.TransactionManager;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.RejectDAO;
import ypfunding.server.persistence.dao.UsersDAO;
import ypfunding.server.util.NotificationUtils;
import ypfunding.server.util.UserUtils;

import java.util.List;

public class AdminService extends Service{
    private final UsersDAO usersDAO;
    private final ProjectsDAO projectsDAO;
    private final RejectDAO rejectDAO;


    public AdminService(TransactionManager transactionManager, UsersDAO usersDAO, ProjectsDAO projectsDAO, RejectDAO rejectDAO) {
        super(transactionManager);
        this.usersDAO = usersDAO;
        this.projectsDAO = projectsDAO;
        this.rejectDAO = rejectDAO;
    }

    /**
     * Admin-only function. Get all admins
     * @param user requested user
     * @return result admins
     */
    public List<UserDTO> getAllAdmins(LoginUser user){

        return transactionManager.execute(conn -> {
            if(UserUtils.checkNotAdmin(user)){
                NotificationUtils.sendNotification(new PermissionDeniedNotification());
                return List.of();
            }
            return usersDAO.getAllAdmins(conn);
        });
    }


    /**
     * Admin-only function. Approve project funding
     * @param user requested user
     * @param projectId project ID
     */
    public void approveProject(LoginUser user, long projectId){

        transactionManager.execute(conn -> {
            // 알림(Notification)만 찍고 넘어가면 핸들러가 SUCCESS를 보내므로 예외로 실패를 알린다
            if(UserUtils.checkNotAdmin(user)){
                throw new BusinessException("관리자만 사용할 수 있는 기능입니다.");
            }

            if(projectsDAO.approveProjectUpdate(conn, projectId) != 1){
                throw new BusinessException("승인 대기 중인 프로젝트가 아닙니다. (#" + projectId + ")");
            }

            return null;
        });
    }

    /**
     * Admin-only function. Reject project funding
     * @param user requested user
     * @param projectId project ID
     * @param reason reason for rejection
     */
    public void rejectFund(LoginUser user, long projectId, String reason){

        transactionManager.execute(conn -> {
            if(UserUtils.checkNotAdmin(user)){
                throw new BusinessException("관리자만 사용할 수 있는 기능입니다.");
            }
            if(projectsDAO.rejectProjectUpdate(conn, projectId) != 1){
                throw new BusinessException("승인 대기 중인 프로젝트가 아닙니다. (#" + projectId + ")");
            }

            RejectDTO rejectDTO = new RejectDTO();
            rejectDTO.setProjectId(projectId);
            rejectDTO.setCreatedAt(DateTimeUtil.now());
            rejectDTO.setReason(reason);
            rejectDAO.insert(conn, rejectDTO);
            return null;
        });
    }

}
