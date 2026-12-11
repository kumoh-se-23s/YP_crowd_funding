package ypfunding.common.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.ProjectFundingStatus;
import ypfunding.common.type.Category;

import java.time.LocalDateTime;

@Getter
@Setter
@ToString
public class ProjectQueryDTO {
    private Long projectId;
    private Long userId;
    private String title;
    private String description;
    private Long goal;
    private Integer duration;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private ApprovalStatus approvalStatus;
    private Category categoryName;
    private Long supporterCount;
    private Long soldPrice;
    private Double fundProgress;
    private ProjectFundingStatus projectFundingStatus;
    private Long likeCount;
}
