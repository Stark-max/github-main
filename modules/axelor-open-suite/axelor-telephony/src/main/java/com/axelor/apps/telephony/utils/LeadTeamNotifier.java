package com.axelor.apps.telephony.utils;

import com.axelor.auth.db.User;
import com.axelor.db.Model;
import com.axelor.inject.Beans;
import com.axelor.message.db.Message;
import com.axelor.message.db.Template;
import com.axelor.message.db.EmailAddress;
import com.axelor.message.db.repo.EmailAddressRepository;
import com.axelor.message.db.repo.MessageRepository;
import com.axelor.message.service.MailMessageService;
import com.axelor.message.service.MessageService;
import com.axelor.message.service.TemplateMessageService;
import com.axelor.team.db.Team;
import com.axelor.apps.crm.db.Lead;

import javax.mail.MessagingException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class LeadTeamNotifier {

    public static void notifyTeam(Lead lead, String subject, String body, Template templateOrNull) {

        final Team team = lead.getTeam();
        if (team == null || team.getMembers() == null || team.getMembers().isEmpty()) {
            return; // нечем уведомлять
        }

        // 1) Внутренние уведомления (иконка-колокольчик) каждому участнику team
        final MailMessageService mailMsgSvc = Beans.get(MailMessageService.class);
        for (User user : team.getMembers()) {
            if (user == null) continue;
            // перегрузка с привязкой к записи: появится в обсуждении лида
            mailMsgSvc.sendNotification(
                    user,
                    subject,
                    body,
                    lead.getId(),
                    Lead.class
            );
        }

        // 2) Email письма всей команде
        try {
            final TemplateMessageService tmplSvc = Beans.get(TemplateMessageService.class);
            final MessageService msgSvc = Beans.get(MessageService.class);
            final EmailAddressRepository emailRepo = Beans.get(EmailAddressRepository.class);

            Message msg = null;

            if (templateOrNull != null) {
                // Используем шаблон
                msg = tmplSvc.generateMessage(lead, templateOrNull);
            } else {
                // Создаем простое сообщение без шаблона
                List<EmailAddress> toEmailAddressList = new ArrayList<>();

                // Собираем email адреса всех участников команды
                for (User user : team.getMembers()) {
                    if (user.getPartner() != null &&
                            user.getPartner().getEmailAddress() != null &&
                            user.getPartner().getEmailAddress().getAddress() != null) {

                        EmailAddress emailAddr = user.getPartner().getEmailAddress();
                        // Получаем управляемый объект из репозитория
                        EmailAddress managedEmail = emailRepo.find(emailAddr.getId());
                        if (managedEmail != null) {
                            toEmailAddressList.add(managedEmail);
                        }
                    }
                }

                if (toEmailAddressList.isEmpty()) {
                    return; // Нет email адресов для отправки
                }

                // Создаем сообщение используя правильную сигнатуру метода
                msg = msgSvc.createMessage(
                        Lead.class.getName(),          // model
                        lead.getId(),                  // id
                        subject,                       // subject
                        body,                          // content
                        null,                          // fromEmailAddress (null = по умолчанию)
                        null,                          // replyToEmailAddressList
                        toEmailAddressList,            // toEmailAddressList
                        null,                          // ccEmailAddressList
                        null,                          // bccEmailAddressList
                        null,                          // metaFiles
                        null,                          // addressBlock
                        MessageRepository.MEDIA_TYPE_EMAIL, // mediaTypeSelect
                        null,                          // emailAccount (null = по умолчанию)
                        null                           // signature
                );
            }

            // Отправляем сообщение
            if (msg != null) {
                msgSvc.sendMessage(msg);
            }

        } catch (Exception e) {
            throw new RuntimeException("Ошибка при отправке уведомлений команде", e);
        }
    }

    // Упрощенная версия без шаблона
    public static void notifyTeam(Lead lead, String subject, String body) {
        notifyTeam(lead, subject, body, null);
    }
}