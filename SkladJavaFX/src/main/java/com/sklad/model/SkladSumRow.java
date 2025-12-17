package com.sklad.model;

import javafx.beans.property.*;
import java.math.BigDecimal;

public class SkladSumRow {
    private final StringProperty grupa = new SimpleStringProperty("");
    private final ObjectProperty<BigDecimal> suma = new SimpleObjectProperty<>(BigDecimal.ZERO);

    public SkladSumRow(String grupa, BigDecimal suma) {
        this.grupa.set(grupa == null ? "" : grupa);
        this.suma.set(suma == null ? BigDecimal.ZERO : suma);
    }

    public String getGrupa() { return grupa.get(); }
    public void setGrupa(String v) { grupa.set(v == null ? "" : v); }
    public StringProperty grupaProperty() { return grupa; }

    public BigDecimal getSuma() { return suma.get(); }
    public void setSuma(BigDecimal v) { suma.set(v == null ? BigDecimal.ZERO : v); }
    public ObjectProperty<BigDecimal> sumaProperty() { return suma; }
}
