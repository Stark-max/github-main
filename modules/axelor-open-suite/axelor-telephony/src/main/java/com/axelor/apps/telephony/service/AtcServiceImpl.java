package com.axelor.apps.telephony.service;

import com.axelor.app.AppSettings;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.PartnerRepository;
import com.axelor.apps.crm.db.Event;
import com.axelor.apps.crm.db.Lead;
import com.axelor.apps.crm.db.repo.EventRepository;
import com.axelor.apps.crm.db.repo.LeadManagementRepository;
import com.axelor.apps.crm.service.EventService;
import com.axelor.apps.crm.service.LeadService;
import com.axelor.apps.telephony.utils.ContactNormalizer;
import com.axelor.apps.telephony.utils.LeadTeamNotifier;
import com.axelor.apps.telephony.utils.PbxDomain;
import com.axelor.auth.AuthUtils;
import com.axelor.auth.db.User;
import com.axelor.team.db.Team;
import com.axelor.team.db.repo.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class AtcServiceImpl implements AtcService {

    private static final Logger log = LoggerFactory.getLogger(AtcService.class);

    @Inject
    private LeadService leadService;
    @Inject private EventService eventService;
    @Inject private LeadManagementRepository leadRepo;
    @Inject private PartnerRepository partnerRepo;
    @Inject private TeamRepository teamRepo;

    private final ObjectMapper om = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Transactional(rollbackOn = Exception.class)
    @Override
    public Map<String, Object> intakeLead(Map<String, Object> data) {
        validateNotEmpty(data, "Пустые данные");

        final String company   = asStr(data.get("company"));
        final String firstName = asStr(data.get("firstName"));
        final String lastName  = asStr(data.get("lastName"));
        final String phoneE164 = ContactNormalizer.normalizeKgE164(asStr(data.get("phone")));
        final String emailCanon= ContactNormalizer.canonicalEmail(asStr(data.get("email")));

        require(!isBlank(company),   "Поле 'company' обязательно");
        require(!isBlank(firstName), "Поле 'firstName' обязательно");
        require(!isBlank(lastName),  "Поле 'lastName' обязательно");
        require(!isBlank(phoneE164), "Поле 'phone' должно быть в формате +996XXXXXXXXX");

        Lead lead = findLead(emailCanon, phoneE164);
        if (lead != null) {
            ensureDomain(lead, company, false);
            leadRepo.save(lead);
            Event ev = createLeadTask(lead, company);
            return rsp("Задача создана для существующего лида", lead, ev, true, false);
        }

        Partner partner = findPartner(emailCanon, phoneE164);
        Team defaultTeam = getDefaultTeam();

        if (partner != null) {
            Lead newLead = null;
            try {
                newLead = leadService.createLead(
                        coalesce(company, partner.getName()), lastName, firstName,
                        null, phoneE164, emailCanon, null, null,
                        "Создан из ATC (по существующему клиенту id=" + partner.getId() + ")",
                        null, null, null, partner);
            } catch (AxelorException e) {
                throw new RuntimeException(e);
            }
            if (defaultTeam != null) newLead.setTeam(defaultTeam);
            ensureDomain(newLead, coalesce(company, partner.getName()), false);
            leadRepo.save(newLead);
            Event ev = createLeadTask(newLead, company);
            return rsp("Создан лид по существующему клиенту и задача", newLead, ev, false, true);
        }

        Lead created = null;
        try {
            created = leadService.createLead(
                    company, lastName, firstName, null, phoneE164, emailCanon,
                    null, null, "Создан из ATC (новый контакт)", null, null, null, null);
        } catch (AxelorException e) {
            throw new RuntimeException(e);
        }
        if (defaultTeam != null) created.setTeam(defaultTeam);
        ensureDomain(created, company, false);
        leadRepo.save(created);
        Event ev = createLeadTask(created, company);
        return rsp("Создан новый лид и задача", created, ev, false, false);
    }

    @Transactional(rollbackOn = Exception.class)
    @Override
    public Response sendProvision(Long leadId, String phoneRaw, String emailRaw, String templateId) {
        require(!isBlank(templateId), "Поле 'templateId' обязательно");

        final String phoneE164 = ContactNormalizer.normalizeKgE164(phoneRaw);
        final String emailCanon= ContactNormalizer.canonicalEmail(emailRaw);

        Lead lead = findLeadByIdEmailPhone(leadId, emailCanon, phoneE164);
        require(lead != null, "Лид не найден (нужен leadId, либо валидный email/phone)");

        ensureDomain(lead, coalesce(lead.getEnterpriseName(), lead.getFullName()), false);
        leadRepo.save(lead);

        final String phone = ContactNormalizer.normalizeKgE164(coalesce(lead.getMobilePhone(), lead.getFixedPhone()));
        require(!isBlank(phone), "У лида нет телефона для отправки");

        String email = (lead.getEmailAddress() != null) ? lead.getEmailAddress().getAddress() : null;
        email = ContactNormalizer.canonicalEmail(coalesce(email, emailCanon));
        require(!isBlank(email), "У лида нет email для отправки");

        Map<String, Object> payload = Map.of(
                "domain", lead.getDomainEvent(),
                "phone", phone,
                "email", email,
                "template_id", templateId
        );

        AppSettings conf = AppSettings.get();
        String url   = conf.get("atc.remote.url");
        String token = conf.get("atc.remote.token");
        require(!isBlank(url), "Не задан 'atc.remote.url' в application.properties");

        HttpRequest.Builder rb = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(writeJson(payload)));
        if (!isBlank(token)) rb.header("Authorization", "Bearer " + token);

        try {
            HttpResponse<String> resp = http.send(rb.build(), HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            Map<String, Object> out = new HashMap<>();
            out.put("providerStatus", code);
            out.put("providerBody", resp.body());
            try { out.put("providerJson", readJsonAsMap(resp.body())); } catch (Exception ignore) {}
            out.put("sent", payload);
            if (code / 100 == 2) return Response.ok(out).build();
            return Response.status(Response.Status.BAD_GATEWAY).entity(out).build();
        } catch (Exception e) {
            throw new WebApplicationException("Ошибка отправки в провайдера ATC: " + e.getMessage(),
                    Response.Status.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public Lead findLead(String emailCanon, String phoneE164) {
        if (!isBlank(emailCanon)) {
            Lead byMail = leadRepo.all()
                    .filter("self.emailAddress IS NOT NULL AND lower(self.emailAddress.address) = :e")
                    .bind("e", emailCanon).fetchOne();
            if (byMail != null) return byMail;
        }
        if (!isBlank(phoneE164)) {
            return leadRepo.all()
                    .filter("self.fixedPhone = :p OR self.mobilePhone = :p")
                    .bind("p", phoneE164).fetchOne();
        }
        return null;
    }

    @Override
    public Partner findPartner(String emailCanon, String phoneE164) {
        if (!isBlank(emailCanon)) {
            Partner byMail = partnerRepo.all()
                    .filter("self.emailAddress IS NOT NULL AND lower(self.emailAddress.address) = :e")
                    .bind("e", emailCanon).fetchOne();
            if (byMail != null) return byMail;
        }
        if (!isBlank(phoneE164)) {
            return partnerRepo.all()
                    .filter("self.fixedPhone = :p OR self.mobilePhone = :p")
                    .bind("p", phoneE164).fetchOne();
        }
        return null;
    }

    @Override
    public Lead findLeadByIdEmailPhone(Long id, String emailCanon, String phoneE164) {
        if (id != null) {
            Lead lead = leadRepo.find(id);
            if (lead != null) return lead;
        }
        return findLead(emailCanon, phoneE164);
    }

    @Override
    public void ensureDomain(Lead lead, String companyName, boolean overwrite) {
        String base = isBlank(companyName) ? coalesce(lead.getEnterpriseName(), lead.getFullName()) : companyName;
        String label = PbxDomain.slugCompany(base);
        if (isBlank(label)) label = "pbx" + System.currentTimeMillis();
        label = PbxDomain.ensureUniqueByLead(label); // предотвращаем коллизии
        String fqdn = label + ".pbx.mycloud.kg";
        if (overwrite || isBlank(lead.getDomainEvent())) lead.setDomainEvent(fqdn);
    }

    @Override
    public Event createLeadTask(Lead lead, String enterpriseName) {
        String subj = "Запрос на создание АТС для (" + coalesce(enterpriseName, coalesce(lead.getEnterpriseName(), lead.getFullName())) + ")";
        LocalDateTime from = LocalDateTime.now();
        LocalDateTime to   = from.plusMinutes(30);
        User assignee = lead.getUser() != null ? lead.getUser() : AuthUtils.getUser();
        Event ev = eventService.createEvent(from, to, assignee, "Автоматически создано из ATC",
                EventRepository.TYPE_TASK, subj);
        ev.setEventLead(lead);
        ev.setTeam(lead.getTeam());
        ev.setStatusSelect(EventRepository.STATUS_PLANNED);
        eventService.saveEvent(ev);
        LeadTeamNotifier.notifyTeam(lead, "Создана новая задача: " + subj,
                "Тема: " + subj + "\nВремя: " + ev.getStartDateTime() + " - " + ev.getEndDateTime());
        return ev;
    }

    @Override
    public Team getDefaultTeam() {
        AppSettings s = AppSettings.get();
        String id = s.get("crm.lead.default.team.id");
        if (!isBlank(id)) try { Team t = teamRepo.find(Long.parseLong(id.trim())); if (t != null) return t; } catch (NumberFormatException ignore) {}
        String code = s.get("crm.lead.default.team.code");
        if (!isBlank(code)) {
            Team t = teamRepo.all().filter("self.code = :code").bind("code", code.trim()).fetchOne();
            if (t != null) return t;
        }
        return null;
    }

    @Override
    public String writeJson(Object o) { try { return om.writeValueAsString(o); } catch (Exception e) { throw new RuntimeException(e); } }
    @SuppressWarnings("unchecked") private Map<String, Object> readJsonAsMap(String s) throws Exception { return om.readValue(s, Map.class); }

    // misc
    private static boolean isBlank(String s){ return s == null || s.trim().isEmpty(); }
    private static String asStr(Object o){ return o == null ? null : String.valueOf(o); }
    private static String coalesce(String a, String b){ return isBlank(a) ? b : a; }
    private static void validateNotEmpty(Map<?,?> m, String msg){ if (m == null || m.isEmpty()) throw bad(msg); }
    private static void require(boolean ok, String msg){ if (!ok) throw bad(msg); }
    private static WebApplicationException bad(String msg){ return new WebApplicationException(msg, Response.Status.BAD_REQUEST); }

    private Map<String,Object> rsp(String message, Lead lead, Event ev, boolean existsLead, boolean existsPartner){
        Map<String,Object> m = new HashMap<>();
        m.put("message", message);
        m.put("leadId", lead.getId());
        m.put("eventId", ev != null ? ev.getId() : null);
        m.put("domainEvent", lead.getDomainEvent());
        m.put("existsLead", existsLead);
        m.put("existsPartner", existsPartner);
        return m;
    }
}
