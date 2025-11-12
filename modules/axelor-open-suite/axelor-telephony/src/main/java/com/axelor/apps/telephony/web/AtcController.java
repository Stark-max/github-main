package com.axelor.apps.telephony.web;

import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.crm.db.Event;
import com.axelor.apps.telephony.db.Atc;
import com.axelor.apps.telephony.db.repo.AtcRepository;
import com.axelor.apps.telephony.service.AtcProvisionClient;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;

import com.axelor.apps.crm.db.repo.EventRepository;
import com.axelor.apps.crm.db.Lead;

public class AtcController {

    public void revealPassword(ActionRequest req, ActionResponse resp) {
        Atc atc = req.getContext().asType(Atc.class);
        if (atc.getId() == null) {
            resp.setError("Сначала сохраните запись.");
            return;
        }
        AtcRepository repo = Beans.get(AtcRepository.class);
        Atc fresh = repo.find(atc.getId());
        if (fresh == null) {
            resp.setError("Запись не найдена.");
            return;
        }
        String pwd = fresh.getPassword();
        resp.setInfo("Пароль: " + pwd);
    }

    public void sendAtcLead(ActionRequest request, ActionResponse response) {
        try {
            EventRepository evRepo = Beans.get(EventRepository.class);
            Event ctx = request.getContext().asType(Event.class);
            if (ctx.getId() == null) { response.setError("Сначала сохраните задание."); return; }
            Event ev = evRepo.find(ctx.getId());

            Lead lead = ev.getEventLead();
            if (lead == null) { response.setError("К заданию должен быть привязан Лид."); return; }

            // 1) соберём РОВНО эти четыре поля
            String templateId = String.valueOf(request.getContext().get("templateId"));
            if (templateId == null || templateId.isBlank()) {
                response.setError("Нужно указать templateId в форме.");
                return;
            }

            String domain = lead.getDomainEvent();
            if (domain == null || domain.isBlank()) {
                response.setError("У лида отсутствует domainEvent — сперва сгенерируйте домен.");
                return;
            }

            String phone = lead.getMobilePhone() != null ? lead.getMobilePhone() : lead.getFixedPhone();
            String email = lead.getEmailAddress() != null ? lead.getEmailAddress().getAddress() : null;

            if (phone == null || phone.isBlank()) { response.setError("У лида нет телефона."); return; }
            if (email == null || email.isBlank()) { response.setError("У лида нет email."); return; }

            // 2) стреляем в провайдера
            AtcProvisionClient client = Beans.get(AtcProvisionClient.class);
            AtcProvisionClient.ProvisionResult res = client.send(domain, phone, email, templateId);

            if (res.isOk()) {
                response.setInfo("ATC: отправлено (" + res.status + ")");
                response.setReload(true);
            } else {
                response.setError("Ошибка ATC (" + res.status + "): " + (res.body != null ? res.body : ""));
            }

        } catch (Exception e) {
            TraceBackService.trace(response, e);
        }
    }

    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
    private static String nz(String a, String b) { return isBlank(a) ? b : a; }
}
