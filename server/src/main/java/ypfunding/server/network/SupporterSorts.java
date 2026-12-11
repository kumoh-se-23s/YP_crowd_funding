package ypfunding.server.network;

import ypfunding.common.type.SupporterSortType;
import ypfunding.server.persistence.dao.ColumnsEnum;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.dynamicsql.col.SimpleOrderBySelector;

/**
 * 서포터 목록 정렬 방식(SupporterSortType)을 SQL 정렬 조건으로 바꾼다. (D 담당 핸들러 공용)
 * - 최신순: 시작일 내림차순 (방향 선택 없음)
 * - 모집금액순: 프로젝트 모금액
 * - 마감임박순: 마감일
 * - 좋아요순: 프로젝트 좋아요 수
 */
final class SupporterSorts {

    // 프로젝트 조회 SQL(ProjectQueryDAO)이 SELECT에 붙이는 모금액·좋아요 수 별칭. ORDER BY에서 별칭으로 정렬한다
    private enum AliasColumns implements ColumnsEnum {
        PROJECT_SOLD_PRICE("project_sold_price"),
        LIKE_COUNT("like_count");

        private final String name;

        AliasColumns(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private SupporterSorts() {
    }

    static SimpleOrderBySelector of(SupporterSortType sortType, boolean ascending) {
        if (sortType == null) {
            sortType = SupporterSortType.LATEST;
        }
        return switch (sortType) {
            case AMOUNT -> new SimpleOrderBySelector(AliasColumns.PROJECT_SOLD_PRICE, ascending);
            case ENDSOON -> new SimpleOrderBySelector(ProjectsDAO.Columns.END_DATE, ascending);
            case LIKES -> new SimpleOrderBySelector(AliasColumns.LIKE_COUNT, ascending);
            case LATEST -> new SimpleOrderBySelector(ProjectsDAO.Columns.START_DATE, false);
        };
    }
}
