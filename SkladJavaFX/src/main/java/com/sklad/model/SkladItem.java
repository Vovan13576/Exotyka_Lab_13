package com.sklad.model;

import javafx.beans.property.*;
import java.math.BigDecimal;

public class SkladItem {
    private final IntegerProperty npp = new SimpleIntegerProperty();
    private final StringProperty grupa = new SimpleStringProperty("");
    private final StringProperty nazva = new SimpleStringProperty("");
    private final StringProperty vyrobnyk = new SimpleStringProperty("");
    private final IntegerProperty kilkist = new SimpleIntegerProperty(0);

    // Ціна в ОБРАНІЙ валюті (UAH/USD/EUR...)
    private final ObjectProperty<BigDecimal> cina = new SimpleObjectProperty<>(BigDecimal.ZERO);

    // Валюта ціни (наприклад "UAH", "USD", "EUR")
    private final StringProperty valuta = new SimpleStringProperty("UAH");

    // Вартість завжди в ГРН (UAH)
    private final ObjectProperty<BigDecimal> vartistUAH = new SimpleObjectProperty<>(BigDecimal.ZERO);

    public SkladItem(int npp, String grupa, String nazva, String vyrobnyk, int kilkist, BigDecimal cina, String valuta) {
        this.npp.set(npp);
        this.grupa.set(grupa == null ? "" : grupa);
        this.nazva.set(nazva == null ? "" : nazva);
        this.vyrobnyk.set(vyrobnyk == null ? "" : vyrobnyk);
        this.kilkist.set(kilkist);
        this.cina.set(cina == null ? BigDecimal.ZERO : cina);
        this.valuta.set(valuta == null || valuta.isBlank() ? "UAH" : valuta);
    }

    public int getNpp() { return npp.get(); }
    public void setNpp(int v) { npp.set(v); }
    public IntegerProperty nppProperty() { return npp; }

    public String getGrupa() { return grupa.get(); }
    public void setGrupa(String v) { grupa.set(v == null ? "" : v); }
    public StringProperty grupaProperty() { return grupa; }

    public String getNazva() { return nazva.get(); }
    public void setNazva(String v) { nazva.set(v == null ? "" : v); }
    public StringProperty nazvaProperty() { return nazva; }

    public String getVyrobnyk() { return vyrobnyk.get(); }
    public void setVyrobnyk(String v) { vyrobnyk.set(v == null ? "" : v); }
    public StringProperty vyrobnykProperty() { return vyrobnyk; }

    public int getKilkist() { return kilkist.get(); }
    public void setKilkist(int v) { kilkist.set(v); }
    public IntegerProperty kilkistProperty() { return kilkist; }

    public BigDecimal getCina() { return cina.get(); }
    public void setCina(BigDecimal v) { cina.set(v == null ? BigDecimal.ZERO : v); }
    public ObjectProperty<BigDecimal> cinaProperty() { return cina; }

    public String getValuta() { return valuta.get(); }
    public void setValuta(String v) { valuta.set(v == null || v.isBlank() ? "UAH" : v); }
    public StringProperty valutaProperty() { return valuta; }

    public BigDecimal getVartistUAH() { return vartistUAH.get(); }
    public void setVartistUAH(BigDecimal v) { vartistUAH.set(v == null ? BigDecimal.ZERO : v); }
    public ObjectProperty<BigDecimal> vartistUAHProperty() { return vartistUAH; }
}
