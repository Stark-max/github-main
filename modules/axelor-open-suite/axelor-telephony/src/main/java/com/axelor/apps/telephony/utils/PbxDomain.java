package com.axelor.apps.telephony.utils;

import com.axelor.apps.crm.db.repo.LeadManagementRepository;
import com.axelor.apps.telephony.db.repo.AtcRepository;
import com.axelor.inject.Beans;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

public class PbxDomain {

    private static final Set<String> LEGAL_FORMS = new HashSet<>(Arrays.asList(
            "осоо","ооо","тоо","ип","оао","зао","чп","муп","гуп","кфх","жч",
            "llc","ltd","inc","corp","company","co","too","ooo","osoo"
    ));
    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "и","and","&","the"
    ));
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");
    private static final int LABEL_LIMIT = 63;

    /** Сгенерить label (часть слева от .pbx.mycloud.kg) */
    public static String slugCompany(String original) {
        if (original == null) return "";
        String s = original
                .replace('«',' ').replace('»',' ').replace('"',' ')
                .replace('“',' ').replace('”',' ').replace('(', ' ')
                .replace(')', ' ').replace('—',' ').replace('-', ' ')
                .replace('/', ' ').replace('\\',' ').replace(',', ' ')
                .replace('.', ' ').replace(':',' ').replace(';',' ')
                .replace('\'',' ')
                .toLowerCase(Locale.ROOT).trim();

        List<String> tokens = new ArrayList<>();
        for (String t : s.split("\\s+")) {
            String x = t.replace(".", "").trim();
            if (x.isEmpty()) continue;
            if (LEGAL_FORMS.contains(x)) continue;
            if (STOPWORDS.contains(x)) continue;
            tokens.add(x);
        }
        String joined = String.join("", tokens);
        String latin = translit(joined);
        String folded = Normalizer.normalize(latin, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        String cleaned = NON_ALNUM.matcher(folded.toLowerCase(Locale.ROOT)).replaceAll("");
        if (cleaned.length() > LABEL_LIMIT) cleaned = cleaned.substring(0, LABEL_LIMIT);
        return cleaned;
    }

    /** Обеспечить уникальность среди лидов по полю domainEvent (опционально) */
    public static String ensureUniqueByLead(String label) {
        LeadManagementRepository repo = Beans.get(LeadManagementRepository.class);
        String candidate = label;
        int idx = 2;
        while (repo.all().filter("self.domainEvent = :d").bind("d", candidate + ".pbx.mycloud.kg").fetchOne() != null) {
            String next = label + idx;
            if (next.length() > LABEL_LIMIT) next = next.substring(0, LABEL_LIMIT);
            candidate = next;
            if (++idx > 99) break;
        }
        return candidate;
    }

    private static String translit(String s) {
        StringBuilder sb = new StringBuilder(s.length()*2);
        for (int i = 0; i < s.length(); i++) sb.append(mapChar(s.charAt(i)));
        return sb.toString();
    }
    private static String mapChar(char ch) {
        switch (ch) {
            case 'а': return "a";  case 'б': return "b";  case 'в': return "v";
            case 'г': return "g";  case 'д': return "d";  case 'е': return "e";
            case 'ё': return "yo"; case 'ж': return "zh"; case 'з': return "z";
            case 'и': return "i";  case 'й': return "y";  case 'к': return "k";
            case 'л': return "l";  case 'м': return "m";  case 'н': return "n";
            case 'о': return "o";  case 'п': return "p";  case 'р': return "r";
            case 'с': return "s";  case 'т': return "t";  case 'у': return "u";
            case 'ф': return "f";  case 'х': return "h";  case 'ц': return "ts";
            case 'ч': return "ch"; case 'ш': return "sh"; case 'щ': return "shch";
            case 'ъ': return "";   case 'ы': return "y";  case 'ь': return "";
            case 'э': return "e";  case 'ю': return "yu"; case 'я': return "ya";
            case 'ң': case 'ҥ': return "ng"; case 'ө': case 'ӧ': return "o";
            case 'ү': case 'ӱ': return "u";
            default: return String.valueOf(ch);
        }
    }
}
