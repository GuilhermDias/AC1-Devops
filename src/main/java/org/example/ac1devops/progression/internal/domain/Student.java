package org.example.ac1devops.progression.internal.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.example.ac1devops.progression.api.Level;

/**
 * Aluno da plataforma de Educacao Continuada Gamificada.
 *
 * <p>POJO puro refatorado para a fase BLUE: mantém a lógica de acumular XP,
 * subir de nível registrando o histórico e continuar acumulando no nível máximo.</p>
 */
public class Student {

    private final String name;
    private final String email;
    private final String cargo;
    private final String area;
    private int xpTotal = 0;
    private Level level = Level.BRONZE;
    private final List<LevelUpEvent> levelUpEvents = new ArrayList<>();

    public Student(String name) {
        this(name, null, null, null);
    }

    public Student(String name, String email, String cargo, String area) {
        this.name = name;
        this.email = email;
        this.cargo = cargo;
        this.area = area;
    }

    /** Novo colaborador, com os dados normalizados: o e-mail identifica a pessoa, qualquer que seja a caixa. */
    public static Student colaborador(String name, String email, String cargo, String area) {
        return new Student(name.trim(), email.trim().toLowerCase(Locale.ROOT), cargo.trim(), area.trim());
    }

    /**
     * Soma {@code amount} ao XP total e gerencia a promoção de níveis.
     *
     * @param reason motivo da concessao de XP
     * @param amount quantidade de XP recebida
     */
    public void receiveXp(String reason, int amount) {
        if (amount <= 0) {
            return;
        }
        xpTotal += amount;
        processLevelUp();
    }

    /**
     * Extrai a lógica de progressão de níveis para melhorar a legibilidade.
     */
    private void processLevelUp() {
        Level nivelAlcancado = Level.fromXp(xpTotal);
        while (level.ordinal() < nivelAlcancado.ordinal()) {
            Level proximoNivel = Level.values()[level.ordinal() + 1];
            levelUpEvents.add(new LevelUpEvent(level, proximoNivel));
            level = proximoNivel;
        }
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getCargo() {
        return cargo;
    }

    public String getArea() {
        return area;
    }

    public int getXpTotal() {
        return xpTotal;
    }

    public Level getLevel() {
        return level;
    }

    public List<LevelUpEvent> getLevelUpEvents() {
        return levelUpEvents;
    }
}   