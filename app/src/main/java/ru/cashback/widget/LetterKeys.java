package ru.cashback.widget;

import java.util.ArrayList;
import java.util.List;

final class LetterKeys {
    static final String[] ALPHABETS={
        "абвгдеёжзийклмнопрстуфхцчшщъыьэюя ",
        "abcdefghijklmnopqrstuvwxyz ",
        "0123456789-+&' "
    };

    static List<String> groups(String letters,int count) {
        List<String> result=new ArrayList<>();
        int step=(letters.length()+count-1)/count;
        for (int i=0;i<letters.length();i+=step) {
            result.add(letters.substring(i,Math.min(letters.length(),i+step)));
        }
        return result;
    }

    static String label(String letters) {
        if (letters.length()==1) return letters.equals(" ")?"␣":letters;
        return label(letters.substring(0,1))+"–"+label(letters.substring(letters.length()-1));
    }

    static String append(String query,String letter) {
        return query.length()>=64?query:query+letter;
    }

    static String backspace(String query) {
        return query.isEmpty()?query:query.substring(0,query.offsetByCodePoints(query.length(),-1));
    }
}
