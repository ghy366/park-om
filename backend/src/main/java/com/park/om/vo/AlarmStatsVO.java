package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class AlarmStatsVO implements Serializable {
    private Long total = 0L;
    private Long urgent = 0L;
    private Long serious = 0L;
    private Long unconfirmed = 0L;
    private Long processing = 0L;
    private Long todayNew = 0L;
    private Long todayRecovered = 0L;
    private Long mockCount = 0L;
    private List<ChartItemVO> levelDistribution = new ArrayList<>();
    private List<ChartItemVO> typeDistribution = new ArrayList<>();
    private List<ChartItemVO> hourlyTrend = new ArrayList<>();
    private List<ChartItemVO> buildingRank = new ArrayList<>();
    private List<ChartItemVO> deviceRank = new ArrayList<>();
}
