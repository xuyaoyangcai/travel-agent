package com.example.travel_agent.vo;

import com.example.travel_agent.po.EvalTask;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EvalTaskPageVo implements Serializable {
    /** 当前页数据 */
    private List<EvalTask> content;
    /** 总条数 */
    private long total;
    /** 当前页码（从 1 开始） */
    private int page;
    /** 每页条数 */
    private int size;
    /** 总页数 */
    private int totalPages;
}
