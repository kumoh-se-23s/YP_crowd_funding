package ypfunding.common.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;


@Getter
@Setter
@ToString
public class ReviewDTO implements Serializable {
    private Long fundId;
    private Integer star;
    private String content;
    private LocalDateTime date;
    private String rewardName;
}
