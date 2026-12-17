package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.*;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Editing is durable without publication validation; only publish writes public tables. */
@Service
@Transactional
public class ActivityDraftService {
    private static final String[] ACTIVITY_FIELDS = ("title image galleryImages video category dateText scheduleText durationText location gatherPlace endPlace waypoints routeText price rating commentCount recruitStatus capacity isFeatured intro introBlocks vehicleRequirementsBlocks logisticsServicesBlocks feeIncludesBlocks feeExcludesBlocks officialArticleUrl guideQrImage riskNotice orderNum status remark").split(" ");
    private static final String[] DAY_FIELDS = "dayLabel title description descriptionBlocks orderNum".split(" ");
    private static final String[] GUARANTEE_FIELDS = "icon title description fullDescription orderNum".split(" ");
    private static final List<String> AUTOMATIC_FIELDS = List.of("price","capacity","recruitStatus","rating","commentCount");
    private static final Set<String> CONTENT_FIELDS = Set.of("title", "image", "galleryImages", "video",
        "routeText", "intro", "introBlocks", "vehicleRequirementsBlocks", "logisticsServicesBlocks",
        "feeIncludesBlocks", "feeExcludesBlocks", "officialArticleUrl", "guideQrImage", "riskNotice");
    private static final String CONTENT_RECEIPT = "_publishedContentVersion";
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final FyActivityMapper mapper;
    private final IFyActivityService activities;
    private final IFyActivityItineraryService itineraries;
    private final IFyActivityGuaranteeService guarantees;

    public ActivityDraftService(JdbcTemplate jdbc, ObjectMapper json, FyActivityMapper mapper,
            IFyActivityService activities, IFyActivityItineraryService itineraries, IFyActivityGuaranteeService guarantees) {
        this.jdbc=jdbc; this.json=json; this.mapper=mapper; this.activities=activities;
        this.itineraries=itineraries; this.guarantees=guarantees;
    }

    public List<Map<String,Object>> list(long owner) {
        return jdbc.query("select * from fy_activity_draft where owner_id=? and state='DRAFT' order by update_time desc",
            (rs, n) -> record(rs, false), owner);
    }

    public Map<String,Object> get(String id, long owner) { return find(id,owner,false); }

    /** Compare without publishing. Resolving an old draft never bypasses the live revision check. */
    public Map<String,Object> compare(String id,long owner,long version) {
        Map<String,Object> row=find(id,owner,true);
        return comparison(row,version);
    }

    private Map<String,Object> comparison(Map<String,Object> row,long version) {
        check("DRAFT".equals(row.get("state")),"草稿已发布，请重新打开活动");
        check(((Number)row.get("version")).longValue()==version,"草稿已在其他窗口更新，请重新打开草稿后核对");
        Long activityId=asLong(row.get("activityId"));
        check(activityId!=null,"新活动无需核对线上版本");
        FyActivity current=mapper.selectFyActivityForUpdate(activityId);
        check(current!=null,"原活动已删除，草稿仍保留，请联系管理员");
        ObjectNode live=liveContent(current);
        JsonNode content=(JsonNode)row.get("content");
        ObjectNode merged=((ObjectNode)content).deepCopy();
        ObjectNode desired=pick(content.path("activity"),ACTIVITY_FIELDS);
        ObjectNode resultActivity=desired.deepCopy();
        ArrayNode changes=json.createArrayNode();
        for(String field:ACTIVITY_FIELDS) {
            JsonNode original=content.path("activityBaseline").path(field), mine=desired.path(field), latest=live.path("activity").path(field);
            if(sameValue(mine,latest)) continue;
            String mode=!original.isMissingNode()&&sameValue(mine,original)?"live":!original.isMissingNode()&&sameValue(latest,original)?"draft":"conflict";
            // Re-publishing an activity that was taken offline must be an explicit decision.
            if(field.equals("status")&&!latest.equals(original)) mode="conflict";
            changes.addObject().put("field",field).put("mode",mode).set("draft",mine);
            ((ObjectNode)changes.get(changes.size()-1)).set("live",latest);
            if(mode.equals("live")) resultActivity.set(field,latest);
        }
        merged.set("activity",resultActivity);
        for(String field:new String[]{"itineraries","guarantees"}) {
            ArrayNode mine=pickRows(content.path(field),field.equals("itineraries")?DAY_FIELDS:GUARANTEE_FIELDS);
            merged.set(field,mine);
            if(!mine.equals(live.path(field))) {
                ObjectNode change=changes.addObject().put("field",field).put("mode","conflict");
                change.set("draft",mine);change.set("live",live.path(field));
            }
        }
        merged.set("activityBaseline",live.path("activity"));
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("version",version);result.put("latestRevision",revision(live));result.put("changes",changes);result.put("content",merged);
        return result;
    }

    public Map<String,Object> reconcile(String id,long owner,JsonNode input) {
        Map<String,Object> row=find(id,owner,true);
        Map<String,Object> compared=comparison(row,version(input));
        check(compared.get("latestRevision").equals(input.path("latestRevision").asText()),"核对期间线上活动又有更新，请重新核对；草稿仍保留");
        ObjectNode content=(ObjectNode)compared.get("content");
        for(JsonNode change:(ArrayNode)compared.get("changes")) {
            if(!"conflict".equals(change.path("mode").asText())) continue;
            String field=change.path("field").asText(), choice=input.path("choices").path(field).asText();
            check(choice.equals("draft")||choice.equals("live"),"请选择每个冲突项要保留的内容；草稿仍保留");
            if(field.equals("status")) check(choice.equals("draft"),"活动已下架，如需重新发布，请明确选择草稿中的上架状态；否则请关闭核对窗口");
            ObjectNode target=field.equals("itineraries")||field.equals("guarantees")?content:(ObjectNode)content.path("activity");
            target.set(field,change.get(choice));
        }
        String body=content.toString();
        check(body.getBytes(StandardCharsets.UTF_8).length<=2_000_000,"合并后草稿过大，请减少内容后重试");
        jdbc.update("update fy_activity_draft set content_json=?,title=?,base_revision=?,version=version+1,update_time=CURRENT_TIMESTAMP where draft_id=? and owner_id=?",
            body,content.path("activity").path("title").asText(""),compared.get("latestRevision"),id,owner);
        return find(id,owner,false);
    }

    private Map<String,Object> find(String id, long owner, boolean lock) {
        List<Map<String,Object>> rows=jdbc.query("select * from fy_activity_draft where draft_id=? and owner_id=?"+(lock?" for update":""),
            (rs,n)->record(rs,true),id,owner);
        check(!rows.isEmpty(),"草稿不存在或不属于当前账号");
        return rows.get(0);
    }

    private Map<String,Object> record(java.sql.ResultSet rs, boolean content) throws java.sql.SQLException {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("id",rs.getString("draft_id")); row.put("activityId",rs.getObject("activity_id"));
        row.put("title",rs.getString("title")); row.put("version",rs.getLong("version"));
        row.put("state",rs.getString("state")); row.put("baseRevision",rs.getString("base_revision"));
        row.put("updatedAt",rs.getTimestamp("update_time").getTime());
        if(content) {
            ObjectNode body=(ObjectNode)read(rs.getString("content_json"));
            JsonNode receipt=body.remove(CONTENT_RECEIPT);
            if(receipt!=null) row.put("publishedContentVersion",receipt.asLong());
            row.put("content",body);
        }
        return row;
    }

    public Map<String,Object> editor(long activityId) {
        FyActivity activity=mapper.selectFyActivityForUpdate(activityId);
        check(activity!=null,"活动不存在");
        ObjectNode content=liveContent(activity);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("content",content); result.put("baseRevision",revision(content));
        return result;
    }

    private ObjectNode liveContent(FyActivity activity) {
        ObjectNode result=json.createObjectNode();
        result.set("activity",pick(json.valueToTree(activity),ACTIVITY_FIELDS));
        FyActivityItinerary day=new FyActivityItinerary(); day.setActivityId(activity.getActivityId());
        FyActivityGuarantee guarantee=new FyActivityGuarantee(); guarantee.setActivityId(activity.getActivityId());
        result.set("itineraries",pickRows(json.valueToTree(itineraries.selectFyActivityItineraryList(day)),DAY_FIELDS));
        result.set("guarantees",pickRows(json.valueToTree(guarantees.selectFyActivityGuaranteeList(guarantee)),GUARANTEE_FIELDS));
        return result;
    }

    public Map<String,Object> save(JsonNode input, long owner) {
        String id=input.path("id").asText();
        check(id.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"),"草稿编号无效");
        long version=version(input);
        Long activityId=input.path("activityId").isNull()||input.path("activityId").isMissingNode()?null:input.path("activityId").asLong();
        check(activityId==null||activityId>0,"活动编号无效");
        JsonNode content=input.path("content");
        check(content.isObject()&&content.path("activity").isObject()&&content.path("itineraries").isArray()&&content.path("guarantees").isArray(),"草稿内容格式无效");
        // Only a successful transaction may issue a receipt for a retried publication.
        content=content.deepCopy();
        ((ObjectNode)content).remove(CONTENT_RECEIPT);
        String body=content.toString(), base=input.path("baseRevision").asText("");
        check(body.getBytes(StandardCharsets.UTF_8).length<=2_000_000,"草稿过大，请减少文字或图片数量");
        check(activityId==null?base.isEmpty():base.matches("[0-9a-f]{64}"),"请重新打开活动后保存草稿");
        String title=content.path("activity").path("title").asText("");
        if(title.length()>200) title=title.substring(0,200);
        if(version==0) {
            // Client-supplied UUID also makes a lost creation response safely retryable.
            jdbc.update("insert into fy_activity_draft(draft_id,owner_id,activity_id,title,content_json,base_revision) values(?,?,?,?,?,?) on duplicate key update draft_id=draft_id",
                id,owner,activityId,title,body,base);
        }
        Map<String,Object> old=find(id,owner,true);
        check("DRAFT".equals(old.get("state")),"这份草稿已发布，请重新打开活动编辑");
        check(Objects.equals(activityId,asLong(old.get("activityId")))&&base.equals(old.get("baseRevision")),"草稿关联活动已变化，请重新打开草稿");
        if(content.equals(old.get("content"))) return old;
        check(((Number)old.get("version")).longValue()==version,"草稿已在其他窗口更新，请重新打开；当前内容仍保留在本机备份");
        jdbc.update("update fy_activity_draft set title=?,content_json=?,version=version+1,update_time=CURRENT_TIMESTAMP where draft_id=? and owner_id=?",title,body,id,owner);
        return find(id,owner,false);
    }

    public void delete(String id,long owner,long version) {
        Map<String,Object> row=find(id,owner,true);
        check("DRAFT".equals(row.get("state"))&&((Number)row.get("version")).longValue()==version,"草稿状态已变化，请刷新草稿箱");
        jdbc.update("delete from fy_activity_draft where draft_id=? and owner_id=?",id,owner);
    }

    /** Publish the editorial portion of an existing activity without entering booking or forecast writes. */
    public Map<String,Object> publishContent(String id, long owner, long version) {
        Map<String,Object> row=find(id,owner,true);
        long savedVersion=((Number)row.get("version")).longValue();
        if(savedVersion==version+1 && Objects.equals(row.get("publishedContentVersion"),version)) return row;
        check("DRAFT".equals(row.get("state")) && savedVersion==version,"草稿状态已变化，请重新打开草稿核对发布结果");
        Long activityId=asLong(row.get("activityId"));
        check(activityId!=null,"请先发布新活动，再单独修改图文");
        FyActivity current=mapper.selectFyActivityForUpdate(activityId);
        check(current!=null && "0".equals(current.getStatus()),"仅已上架的活动可以单独发布图文；草稿已保留");
        ObjectNode previous=liveContent(current);
        ObjectNode content=(ObjectNode)row.get("content");
        ObjectNode desired=(ObjectNode)content.path("activity");
        ObjectNode original=contentBaseline((String)row.get("baseRevision"),content,previous);
        ObjectNode patch=json.createObjectNode();
        for(String field:CONTENT_FIELDS) {
            if(desired.hasNonNull(field) && needsContentWrite(desired.get(field),original.path("activity").path(field),previous.path("activity").path(field))) {
                patch.set(field,desired.get(field));
            }
        }
        // Saving rich introduction blocks also regenerates the legacy plain-text introduction.
        if(patch.has("introBlocks")) {
            JsonNode before=original.path("activity").path("intro"), latest=previous.path("activity").path("intro");
            check(sameValue(before,latest) || sameValue(desired.path("intro"),latest),
                "活动介绍已被其他人更新，请先核对最新活动；草稿仍保留");
        }
        ObjectNode children=previous.deepCopy();
        for(String field:List.of("itineraries","guarantees")) {
            ArrayNode mine=pickRows(content.path(field),field.equals("itineraries")?DAY_FIELDS:GUARANTEE_FIELDS);
            if(needsContentWrite(mine,original.path(field),previous.path(field))) children.set(field,mine);
        }
        if(!children.path("itineraries").equals(previous.path("itineraries"))) validateItineraryTitles(children.path("itineraries"));
        if(!patch.isEmpty()) {
            FyActivity edit=convert(patch,FyActivity.class);
            edit.setActivityId(activityId);
            activities.updateActivityContent(edit);
        }
        if(!children.equals(previous)) replaceChildren(activityId,children,previous);

        // Re-read normalized media/blocks and child rows, and rebase only the unpublished edits.
        ObjectNode live=liveContent(mapper.selectFyActivityForUpdate(activityId));
        ObjectNode remaining=((ObjectNode)live.path("activity")).deepCopy();
        ObjectNode rebased=live.deepCopy();
        boolean pending=content.hasNonNull("booking");
        for(String field:ACTIVITY_FIELDS) {
            if(CONTENT_FIELDS.contains(field) || !desired.has(field)) continue;
            JsonNode value=desired.get(field);
            JsonNode before=original.path("activity").path(field);
            if(!sameValue(value,before) && !sameValue(value,remaining.path(field))) {
                remaining.set(field,value);
                // A later full publish must still detect an unresolved change to the same setting.
                ((ObjectNode)rebased.path("activity")).set(field,before);
                pending=true;
            }
        }
        content.set("activity",remaining);
        content.set("activityBaseline",rebased.path("activity"));
        content.set("itineraries",live.path("itineraries"));
        content.set("guarantees",live.path("guarantees"));
        content.put(CONTENT_RECEIPT,version);
        String body=content.toString();
        check(body.getBytes(StandardCharsets.UTF_8).length<=2_000_000,"更新后的草稿过大，请减少文字或图片数量");
        jdbc.update("update fy_activity_draft set content_json=?,title=?,base_revision=?,state=?,version=version+1,update_time=CURRENT_TIMESTAMP where draft_id=? and owner_id=?",
            body,remaining.path("title").asText(),revision(rebased),pending?"DRAFT":"PUBLISHED",id,owner);
        return find(id,owner,false);
    }

    private ObjectNode contentBaseline(String expected, ObjectNode draft, ObjectNode live) {
        if(expected.equals(revision(live))) {
            ObjectNode base=live.deepCopy();
            for(String field:AUTOMATIC_FIELDS) {
                if(draft.path("activityBaseline").has(field))
                    ((ObjectNode)base.path("activity")).set(field,draft.path("activityBaseline").get(field));
            }
            return base;
        }
        // Existing drafts store their original activity fields and the signature of both child lists.
        // If either side retained the original for each list, its signature recovers the exact base
        // without trusting client-supplied content or persisting a second copy of every itinerary.
        ObjectNode base=json.createObjectNode();
        base.set("activity",pick(draft.path("activityBaseline"),ACTIVITY_FIELDS));
        ArrayNode draftDays=pickRows(draft.path("itineraries"),DAY_FIELDS);
        ArrayNode draftGuarantees=pickRows(draft.path("guarantees"),GUARANTEE_FIELDS);
        for(JsonNode days:List.of(live.path("itineraries"),draftDays)) {
            base.set("itineraries",days);
            for(JsonNode items:List.of(live.path("guarantees"),draftGuarantees)) {
                base.set("guarantees",items);
                if(expected.equals(revision(base))) return base;
            }
        }
        throw new ServiceException("活动内容已被其他人更新，请先核对最新活动；草稿仍保留");
    }

    private static boolean needsContentWrite(JsonNode proposed, JsonNode original, JsonNode live) {
        if(sameValue(proposed,original) || sameValue(proposed,live)) return false;
        check(sameValue(original,live),"同一项活动图文已被其他人修改，请先核对最新活动；草稿仍保留");
        return true;
    }

    private static boolean sameValue(JsonNode left, JsonNode right) {
        return left.isNumber() && right.isNumber() ? left.decimalValue().compareTo(right.decimalValue())==0 : left.equals(right);
    }

    public Map<String,Object> publish(String id,long owner,long version,boolean canAdd,boolean canEdit,boolean canManageTrips) {
        Map<String,Object> row=find(id,owner,true);
        check(((Number)row.get("version")).longValue()==version,"草稿已有新修改，请重新打开后发布");
        Long activityId=asLong(row.get("activityId"));
        if("PUBLISHED".equals(row.get("state"))) {
            check(canAdd||canEdit,"没有查询发布结果的权限");
            check(!row.containsKey("publishedContentVersion"),"此草稿的活动图文已单独发布，请重新打开活动修改团期");
            return row; // Idempotent response after a timeout, including add-only operators.
        }
        check(activityId==null?canAdd:canEdit,"没有发布该活动的权限");
        JsonNode content=(JsonNode)row.get("content");
        ObjectNode previous=null;
        if(activityId!=null) {
            FyActivity current=mapper.selectFyActivityForUpdate(activityId);
            check(current!=null,"原活动不存在，草稿仍保留");
            previous=liveContent(current);
            check(revision(previous).equals(row.get("baseRevision")),"活动已被其他人更新或下架，请先核对最新活动；草稿仍保留");
        }
        FyActivity activity=convert(pick(content.path("activity"),ACTIVITY_FIELDS),FyActivity.class);
        check(activity.getTitle()!=null&&!activity.getTitle().trim().isEmpty(),"请填写活动名称；草稿已保存");
        check(activity.getCategory()!=null&&!activity.getCategory().trim().isEmpty(),"请选择活动分类；草稿已保存");
        // Historic rows may predate today's title/label limits. A booking-only publication
        // keeps those rows as stored and validates a newly created or edited itinerary.
        if(previous==null || !pickRows(content.path("itineraries"),DAY_FIELDS).equals(previous.path("itineraries"))) {
            validateItineraryTitles(content.path("itineraries"));
        }
        activity.setActivityId(activityId); activity.setStatus("0"); activity.setJoined(null);
        // Automatic signup counters/status must not be overwritten by a stale editor snapshot.
        if(previous!=null) {
            for(String field:AUTOMATIC_FIELDS) {
                JsonNode original=content.path("activityBaseline").path(field);
                JsonNode desired=content.path("activity").path(field);
                if(!original.isMissingNode() && !desired.isMissingNode()) {
                    JsonNode latest=previous.path("activity").path(field);
                    check(sameValue(original,desired) || sameValue(desired,latest) || sameValue(original,latest),
                        "同一项活动设置已被其他人更新，请先核对最新活动；草稿仍保留");
                }
                if(sameValue(original,desired)) {
                    if(field.equals("price")) activity.setPrice(null);
                    if(field.equals("capacity")) activity.setCapacity(null);
                    if(field.equals("recruitStatus")) activity.setRecruitStatus(null);
                    if(field.equals("rating")) activity.setRating(null);
                    if(field.equals("commentCount")) activity.setCommentCount(null);
                }
            }
        }
        JsonNode booking=content.path("booking");
        if(!booking.isNull()&&!booking.isMissingNode()) {
            check(canManageTrips,"没有发布团期设置的权限；草稿已保存");
            check(booking.isObject()&&booking.path("values").isObject(),"团期草稿格式无效；草稿已保存");
            check(coordinatePasteApplied(booking),"粘贴的坐标尚未填入或与经纬度不一致，请填入正确坐标或清空粘贴框；草稿已保存");
            Map<String,Object> trip=convert(booking.path("values"),Map.class);
            if(booking.path("gatherOnly").asBoolean(false)) {
                check(activityId!=null && !booking.path("contractOnly").asBoolean(false),"集合点需要选择已有活动和团期；草稿已保存");
                trip.put("update_scope","GATHER_LOCATION");
            } else if(booking.path("contractOnly").asBoolean(false)) {
                check(activityId!=null,"协议补充说明需要选择已有活动和团期；草稿已保存");
                trip.put("update_scope","CONTRACT_TEXT");
            } else {
            trip.put("drive_cents",cents(booking.path("values").path("drive_price")));
            trip.put("ride_cents",cents(booking.path("values").path("ride_price")));
            if("SPLIT".equals(trip.get("quota_mode"))) {
                JsonNode v=booking.path("values");
                check(v.path("drive_capacity").isIntegralNumber()&&v.path("ride_capacity").isIntegralNumber(),"请填写自驾和拼车名额；草稿已保存");
                trip.put("capacity",v.path("drive_capacity").asLong()+v.path("ride_capacity").asLong());
            }
            activity.setBookingTrip(trip);
            if(activityId==null) {
                long price=Long.MAX_VALUE;
                if(!"SPLIT".equals(trip.get("quota_mode"))||booking.path("values").path("drive_capacity").asInt()>0) price=Math.min(price,((Number)trip.get("drive_cents")).longValue());
                if(!"SPLIT".equals(trip.get("quota_mode"))||booking.path("values").path("ride_capacity").asInt()>0) price=Math.min(price,((Number)trip.get("ride_cents")).longValue());
                check(price!=Long.MAX_VALUE,"请至少开放一种报名方式；草稿已保存");
                check(trip.get("capacity") instanceof Number,"请填写团期名额；草稿已保存");
                activity.setPrice(BigDecimal.valueOf(price,2)); activity.setCapacity(((Number)trip.get("capacity")).intValue());
            }
            }
            activity.setBookingTrip(trip);
        }
        if(activityId==null) activities.insertFyActivity(activity); else activities.updateFyActivity(activity);
        activityId=activity.getActivityId();
        replaceChildren(activityId,content,previous);
        jdbc.update("update fy_activity_draft set activity_id=?,content_json=?,state='PUBLISHED',update_time=CURRENT_TIMESTAMP where draft_id=? and owner_id=?",activityId,content.toString(),id,owner);
        return find(id,owner,false);
    }

    private void validateItineraryTitles(JsonNode rows) {
        int index=0;
        for(JsonNode row:rows) {
            String title=row.path("title").asText("");
            int length=title.codePointCount(0,title.length());
            String day="第"+(++index)+"天";
            String label=row.path("dayLabel").asText("");
            int labelLength=label.codePointCount(0,label.length());
            check(labelLength<=20,day+"的天数标记最多20字（当前"+labelLength+"字），请将路线名称填写到当天标题；草稿已保存");
            check(!title.trim().isEmpty(),"请填写"+day+"的行程标题；草稿已保存");
            check(length<=100,day+"标题最多100字（当前"+length+"字），请将详细内容移到当天图文；草稿已保存");
        }
    }

    private void replaceChildren(long activityId,JsonNode content,JsonNode previous) {
        ArrayNode days=pickRows(content.path("itineraries"),DAY_FIELDS);
        ArrayNode items=pickRows(content.path("guarantees"),GUARANTEE_FIELDS);
        boolean daysChanged=previous==null||!days.equals(previous.path("itineraries"));
        boolean guaranteesChanged=previous==null||!items.equals(previous.path("guarantees"));
        check((!daysChanged||days.size()<=100)&&(!guaranteesChanged||items.size()<=100),"行程或保障项目过多；草稿已保存");
        if(daysChanged) {
            mapper.deleteItinerariesForActivity(activityId);
            for(JsonNode node:days) { FyActivityItinerary day=convert(node,FyActivityItinerary.class); day.setActivityId(activityId); itineraries.insertFyActivityItinerary(day); }
        }
        if(guaranteesChanged) {
            mapper.deleteGuaranteesForActivity(activityId);
            for(JsonNode node:items) { FyActivityGuarantee item=convert(node,FyActivityGuarantee.class); item.setActivityId(activityId); guarantees.insertFyActivityGuarantee(item); }
        }
    }

    public void unpublish(long id) {
        check(mapper.selectFyActivityForUpdate(id)!=null,"活动不存在");
        FyActivity activity=new FyActivity(); activity.setActivityId(id); activity.setStatus("1");
        activities.updateFyActivity(activity);
    }

    private boolean coordinatePasteApplied(JsonNode booking) {
        String paste=booking.path("coordinatePaste").asText("").trim();
        if(paste.isEmpty()) return true;
        String[] parts=paste.split("[,，\\s]+",-1);
        if(parts.length!=2) return false;
        try {
            BigDecimal lng=new BigDecimal(parts[0]),lat=new BigDecimal(parts[1]);
            JsonNode values=booking.path("values");
            return lng.abs().compareTo(BigDecimal.valueOf(180))<=0
                && lat.abs().compareTo(BigDecimal.valueOf(90))<=0
                && lng.compareTo(new BigDecimal(values.path("gather_lng").asText("").trim()))==0
                && lat.compareTo(new BigDecimal(values.path("gather_lat").asText("").trim()))==0;
        } catch(NumberFormatException e) { return false; }
    }

    private long cents(JsonNode node) {
        check(node.isNumber(),"请填写自驾和拼车价格；草稿已保存");
        try { long value=node.decimalValue().movePointRight(2).longValueExact(); check(value>=0&&value<=100000000,"价格范围无效"); return value; }
        catch(ArithmeticException e) { throw new ServiceException("价格最多两位小数；草稿已保存"); }
    }
    public static long version(JsonNode input) { JsonNode v=input.path("version"); check(v.isIntegralNumber()&&v.canConvertToLong()&&v.asLong()>=0,"草稿版本无效"); return v.asLong(); }
    private static Long asLong(Object value) { return value==null?null:((Number)value).longValue(); }
    private ObjectNode pick(JsonNode node,String[] fields) { ObjectNode result=json.createObjectNode(); for(String key:fields) result.set(key,node.has(key)?node.get(key):json.nullNode()); return result; }
    private ArrayNode pickRows(JsonNode nodes,String[] fields) { check(nodes.isArray(),"行程或保障格式无效"); ArrayNode result=json.createArrayNode(); for(JsonNode node:nodes) { check(node.isObject(),"行程或保障格式无效"); result.add(pick(node,fields)); } return result; }
    private String revision(ObjectNode content) {
        ObjectNode stable=content.deepCopy();
        ((ObjectNode)stable.path("activity")).remove(AUTOMATIC_FIELDS);
        try { byte[] bytes=MessageDigest.getInstance("SHA-256").digest(stable.toString().getBytes(StandardCharsets.UTF_8)); StringBuilder result=new StringBuilder(); for(byte b:bytes) result.append(String.format("%02x",b)); return result.toString(); }
        catch(Exception e) { throw new IllegalStateException(e); }
    }
    private JsonNode read(String value) { try { return json.readTree(value); } catch(Exception e) { throw new IllegalStateException("草稿内容读取失败",e); } }
    private <T> T convert(JsonNode value,Class<T> type) { try { return json.treeToValue(value,type); } catch(Exception e) { throw new ServiceException("发布内容格式无效，请核对填写内容；草稿已保存"); } }
    private static void check(boolean ok,String message) { if(!ok) throw new ServiceException(message); }
}
