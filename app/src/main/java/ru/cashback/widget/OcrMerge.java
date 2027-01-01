package ru.cashback.widget;

import java.util.*;

/** Сводит два чтения одного снимка. Не заменяет сравнение предложений при сохранении. */
final class OcrMerge {
    private OcrMerge() {}

    private static boolean compatible(String a,String b) {
        return a.isEmpty() || b.isEmpty() || Book.key(a).equals(Book.key(b));
    }

    private static boolean sameRow(Offer text,Offer column) {
        if (!compatible(text.bank,column.bank) || !compatible(text.card,column.card)
                || !compatible(text.program,column.program)) return false;
        String t=Book.key(text.category), c=Book.key(column.category);
        if (!text.kind.equals(column.kind) && !("Категория".equals(text.kind) && !column.program.isEmpty())) return false;
        if (t.equals(c) || misplacedLabel(text,column)) return true;
        if (!column.program.isEmpty()) return c.endsWith(" · "+t);
        if (!text.rate.equals(column.rate)) return false;
        String first=c.split(" ",2)[0];
        // Кнопка справки «?» на правом краю иногда читается как цифра.
        if (t.startsWith(c+" ") && t.substring(c.length()+1).matches("[0-9]")
                && CategoryDictionary.recognizesOcr(c)) return true;
        if (t.contains(" ") && c.startsWith(t+" ") && Parser.continuation(c.substring(t.length()+1))
                && !CategoryDictionary.recognizesOcr(t)) return true;
        // Если полное название само известно словарю, не дополняем его по одному слову.
        return first.length()>=4 && c.contains(" ") && (t.equals(first) && !CategoryDictionary.recognizesOcr(t)
                && c.matches(".+ (в|и|на|с|для) .+")
                || t.startsWith(first+" ") && t.matches(".*(?:перейти|[$?©®]).*"));
    }

    // Значок прочитан как короткая подпись слева, а название после ставки
    // попало в условия. Переносим только подтверждённое вторым чтением название.
    private static boolean misplacedLabel(Offer text,Offer column) {
        if (text.category.length()>2 || text.condition.isEmpty()) return false;
        String first=text.condition.split(" · ",2)[0].replaceFirst(" *[?]+$","");
        return Book.key(first).equals(Book.key(column.category));
    }

    private static String terms(String first,String other) {
        Map<String,String> parts=new LinkedHashMap<>();
        for (String value:new String[]{first,other}) for (String part:value.split(" · ")) {
            if (!part.trim().isEmpty()) parts.putIfAbsent(Book.key(part),part);
        }
        return String.join(" · ",parts.values());
    }

    private static Offer pair(Offer text,Offer column) {
        Offer o=column.copy();
        if (!text.bank.isEmpty()) o.bank=text.bank;
        if (!text.card.isEmpty()) o.card=text.card;
        if (!text.start.isEmpty()) o.start=text.start;
        if (!text.end.isEmpty()) o.end=text.end;
        if (o.ocrOriginal.isEmpty()) o.ocrOriginal=text.ocrOriginal;
        String condition=text.condition;
        if (misplacedLabel(text,column)) {
            int split=condition.indexOf(" · ");
            condition=split<0?"":condition.substring(split+3);
        }
        o.condition=terms(condition,column.condition);
        if (!text.rateWarning.isEmpty() || !column.rateWarning.isEmpty() || !text.rate.equals(column.rate)) {
            o.rate="";
            o.rateWarning=!text.rateWarning.isEmpty()?text.rateWarning:!column.rateWarning.isEmpty()?
                    column.rateWarning:text.rate+"% / "+column.rate+"%";
        }
        return o;
    }

    static List<Offer> combine(List<Offer> full,List<Offer> columns) {
        if (columns.isEmpty()) return new ArrayList<>(full);
        boolean program=!columns.get(0).program.isEmpty();
        List<Offer> result=new ArrayList<>();
        int[] match=new int[full.size()];
        Arrays.fill(match,-1);
        boolean[] used=new boolean[columns.size()];
        // Одна пара на строку. Сначала резервируем точные совпадения, в том числе при повторе названия.
        for (int pass=0;pass<3;pass++) for (int i=0;i<full.size();i++) {
            if (match[i]!=-1) continue;
            Offer row=full.get(i);
            for (int j=0;j<columns.size();j++) {
                Offer col=columns.get(j);
                if (used[j] || pass<2 && !row.rate.equals(col.rate)) continue;
                if (pass==0 && (!Book.key(row.condition).equals(Book.key(col.condition))
                        || !Book.key(row.category).equals(Book.key(col.category)))) continue;
                if (!sameRow(row,col)) continue;
                used[j]=true;
                match[i]=j;
                break;
            }
        }
        // У программы с цветной колонкой только она отделяет партнёров от баннеров.
        // Сохраняем порядок тарифов, не подмешиваем рекламные ставки из полного текста.
        if (program) {
            for (Offer o:columns) result.add(o.copy());
            for (int i=0;i<full.size();i++) {
                Offer row=full.get(i);
                if (match[i]>=0) result.set(match[i],pair(row,columns.get(match[i])));
                else if (CategoryDictionary.recognizesOcr(row.category) && compatible(row.bank,columns.get(0).bank)
                        && compatible(row.card,columns.get(0).card)) {
                    Offer missing=withHeader(row,columns.get(0).bank,columns.get(0).card);
                    missing.program=columns.get(0).program;
                    result.add(missing);
                }
            }
            return result;
        }
        String bank=Batch.common(full,false), card=Batch.common(full,true);
        int next=0;
        for (int i=0;i<full.size();i++) {
            int j=match[i];
            if (j<0) {
                result.add(full.get(i).copy());
                continue;
            }
            while (next<j) {
                if (!used[next]) result.add(withHeader(columns.get(next),bank,card));
                next++;
            }
            result.add(pair(full.get(i),columns.get(j)));
        }
        for (;next<columns.size();next++) if (!used[next]) result.add(withHeader(columns.get(next),bank,card));
        return result;
    }

    private static Offer withHeader(Offer column,String bank,String card) {
        Offer o=column.copy();
        if (compatible(o.bank,bank) && compatible(o.card,card)) {
            if (o.bank.isEmpty()) o.bank=bank;
            if (o.card.isEmpty()) o.card=card;
        }
        return o;
    }
}
