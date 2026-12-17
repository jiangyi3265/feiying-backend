package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.*;
import com.ruoyi.common.exception.ServiceException;

/** Forecast dates use the same Beijing wall clock as stored trip dates. */
public final class TripForecasts {
    private static final Pattern RANGE = Pattern.compile(
        "^(\\d{4})[年/-](\\d{1,2})[月/-](\\d{1,2})日?\\s*(?:—|–|~|～|至|到|-)\\s*(?:(\\d{4})[年/-])?(?:(\\d{1,2})[月/-])?(\\d{1,2})日?$");

    private TripForecasts() {}

    public static List<LocalDate[]> dates(String forecast) {
        List<LocalDate[]> result = new ArrayList<>();
        int lineNumber = 0;
        for (String line : forecast.split("\\r?\\n")) {
            lineNumber++;
            Matcher match = RANGE.matcher(line.trim());
            // Older announcements can contain prose and remain display-only.
            if (!match.matches()) continue;
            try {
                int year = Integer.parseInt(match.group(1));
                int month = Integer.parseInt(match.group(2));
                int endMonth = match.group(5) == null ? month : Integer.parseInt(match.group(5));
                int endYear = match.group(4) == null ? year + (endMonth < month ? 1 : 0) : Integer.parseInt(match.group(4));
                LocalDate start = LocalDate.of(year, month, Integer.parseInt(match.group(3)));
                LocalDate end = LocalDate.of(endYear, endMonth, Integer.parseInt(match.group(6)));
                check(!end.isBefore(start) && ChronoUnit.DAYS.between(start, end) <= 366,
                    "团期预告第" + lineNumber + "行起止日期不正确");
                result.add(new LocalDate[]{start, end});
            } catch (DateTimeException | NumberFormatException error) {
                throw new ServiceException("团期预告第" + lineNumber + "行日期不存在，请检查年份、月份和天数");
            }
        }
        check(result.size() <= 104, "团期预告每次最多安排104期");
        return result;
    }

    public static Map<String,Object> period(LocalDate[] dates, Map<String,Object> template) {
        LocalDateTime originalStart = date(template.get("start_at"));
        LocalDateTime originalEnd = date(template.get("end_at"));
        LocalDateTime originalDeadline = date(template.get("deadline"));
        check(originalStart != null && originalEnd != null && originalDeadline != null,
            "请先完善模板团期的出发、结束及报名截止时间");
        check(originalEnd.isAfter(originalStart) && !originalDeadline.isAfter(originalStart),
            "模板团期时间不正确，请先核对");
        LocalDateTime start = dates[0].atTime(originalStart.toLocalTime()).withNano(0);
        LocalDateTime end = dates[1].atTime(originalEnd.toLocalTime()).withNano(0);
        check(end.isAfter(start), "团期预告结束时间须晚于出发时间，请核对日期及模板的出发、结束时刻");
        return map("start_at", start, "end_at", end,
            "deadline", start.minus(Duration.between(originalDeadline, originalStart)));
    }
}
