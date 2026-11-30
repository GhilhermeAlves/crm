package com.becommerce.crm.clinical.trichology.application.service;

import java.util.Map;

/**
 * Rótulos legíveis das chaves e códigos de resposta usados pelas regras do
 * Copiloto (os mesmos de {@code AnamnesisBinding} e de {@code bindings.ts} no
 * frontend), para as hipóteses não mostrarem códigos como {@code GT_100}.
 */
final class AnamnesisAnswerLabels {

    private static final Map<String, String> QUESTIONS = Map.ofEntries(
            Map.entry("sex", "Sexo"),
            Map.entry("pattern", "Padrão da queda"),
            Map.entry("onset", "Início"),
            Map.entry("daily_shedding", "Queda diária"),
            Map.entry("family_history", "Histórico familiar"),
            Map.entry("recent_triggers", "Gatilhos recentes"),
            Map.entry("postpartum", "Pós-parto"),
            Map.entry("scalp_symptoms", "Sintomas do couro cabeludo"),
            Map.entry("hair_procedures", "Procedimentos no cabelo"),
            Map.entry("acne_hirsutism", "Acne ou hirsutismo"),
            Map.entry("irregular_cycles", "Ciclo irregular"),
            Map.entry("anabolic_use", "Uso de anabolizantes"),
            Map.entry("chief_complaint", "Queixa principal"));

    private static final Map<String, String> ANSWERS = Map.ofEntries(
            Map.entry("true", "Sim"),
            Map.entry("false", "Não"),
            Map.entry("F", "Feminino"),
            Map.entry("M", "Masculino"),
            Map.entry("DIFFUSE_SHEDDING", "Queda espalhada pela cabeça"),
            Map.entry("THINNING_TOP", "Afinamento no topo, entradas ou coroa"),
            Map.entry("PATCHES", "Falhas arredondadas"),
            Map.entry("SCALP_SYMPTOMS", "Principalmente coceira, ardor ou descamação"),
            Map.entry("BREAKAGE", "Fios quebrando no comprimento"),
            Map.entry("LT_3M", "Menos de 3 meses"),
            Map.entry("3_12M", "De 3 a 12 meses"),
            Map.entry("GT_1Y", "Mais de 1 ano"),
            Map.entry("LT_50", "Menos de 50"),
            Map.entry("50_100", "Entre 50 e 100"),
            Map.entry("GT_100", "Mais de 100"),
            Map.entry("FEVER_INFECTION", "Febre alta, COVID ou infecção"),
            Map.entry("SURGERY", "Cirurgia"),
            Map.entry("WEIGHT_LOSS", "Perda de peso rápida ou dieta restritiva"),
            Map.entry("SEVERE_STRESS", "Estresse intenso"),
            Map.entry("NEW_MEDICATION", "Remédio novo"),
            Map.entry("ITCH", "Coceira"),
            Map.entry("BURNING", "Ardor"),
            Map.entry("PAIN", "Dor"),
            Map.entry("OILINESS", "Oleosidade"),
            Map.entry("FLAKING", "Descamação"),
            Map.entry("CHEMICAL", "Química/alisamento"),
            Map.entry("HEAT", "Chapinha ou secador quase todo dia"),
            Map.entry("TIGHT_STYLES", "Penteados presos/apertados"),
            Map.entry("NONE", "Nenhum"));

    private AnamnesisAnswerLabels() {
    }

    /** Ex.: {@code describe("daily_shedding", "GT_100")} → "Queda diária: Mais de 100". */
    static String describe(String key, String value) {
        return QUESTIONS.getOrDefault(key, key) + ": " + ANSWERS.getOrDefault(value, value);
    }
}
