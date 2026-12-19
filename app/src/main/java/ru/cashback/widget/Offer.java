package ru.cashback.widget;

/** Пустая строка обозначает неизвестное значение. Даты в ISO, процент без знака %. */
public class Offer {
    public String kind = "Категория";
    public String bank = "", card = "", category = "", rate = "";
    public String condition = "", start = "", end = "";

    public Offer() {}

    public Offer copy() {
        Offer value = new Offer();
        value.kind = kind;
        value.bank = bank;
        value.card = card;
        value.category = category;
        value.rate = rate;
        value.condition = condition;
        value.start = start;
        value.end = end;
        return value;
    }
}
