package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TripForecastWorker {
    private static final Logger LOG = LoggerFactory.getLogger(TripForecastWorker.class);
    private final OperationsStore db;
    private final TripForecastService forecasts;
    private final Environment env;
    private long cursor;

    public TripForecastWorker(OperationsStore db, TripForecastService forecasts, Environment env) {
        this.db = db;
        this.forecasts = forecasts;
        this.env = env;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 45000)
    public void tick() {
        if (!env.getProperty("FEIYING_OPERATIONS_ENABLED", Boolean.class, false)) return;
        List<Map<String,Object>> rows = db.list("select activity_id from fy_activity where activity_id>? and status='0' and del_flag='0' and coalesce(recruit_closed_manually,0)=0 and schedule_text is not null and schedule_text<>'' order by activity_id limit 50", cursor);
        cursor = rows.size() == 50 ? number(rows.get(rows.size() - 1), "activity_id") : 0;
        for (Map<String,Object> row : rows) {
            long id = number(row, "activity_id");
            try {
                forecasts.synchronize(id, null, "trip-forecast-worker");
            } catch (Exception error) {
                LOG.warn("Activity {} forecast generation deferred ({})", id, error.getClass().getSimpleName());
            }
        }
    }
}
