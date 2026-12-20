package com.becommerce.crm.masterdata.company.domain;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanyPlanModulesTest {

    @Test
    void essentialHasOnlyTheClinicBasics() {
        assertEquals(EnumSet.of(
                CompanyModule.PATIENTS, CompanyModule.AGENDA, CompanyModule.AGENDA_SETTINGS,
                CompanyModule.CATALOG, CompanyModule.DOCUMENTS,
                CompanyModule.TASKS, CompanyModule.STORAGE,
                CompanyModule.PEOPLE, CompanyModule.SUPPLIERS, CompanyModule.EMPLOYEES, CompanyModule.LOCATIONS,
                CompanyModule.PATIENT_BILLING, CompanyModule.TRICHOLOGY),
                CompanyPlan.ESSENTIAL.defaultModules());
    }

    @Test
    void eachPlanIncludesThePreviousOne() {
        CompanyPlan[] plans = CompanyPlan.values();
        for (int i = 1; i < plans.length; i++) {
            assertTrue(plans[i].defaultModules().containsAll(plans[i - 1].defaultModules()),
                    plans[i] + " deveria incluir os módulos de " + plans[i - 1]);
        }
    }

    @Test
    void featuresArriveAtTheProposedPlan() {
        assertTrue(CompanyPlan.STARTER.defaultModules().contains(CompanyModule.FINANCE));
        assertTrue(CompanyPlan.STARTER.defaultModules().contains(CompanyModule.CRM));
        assertTrue(CompanyPlan.STARTER.defaultModules().contains(CompanyModule.SALES));
        assertFalse(CompanyPlan.BUSINESS.defaultModules().contains(CompanyModule.EMAIL_SETTINGS));
        assertFalse(CompanyPlan.STARTER.defaultModules().contains(CompanyModule.INBOX));
        assertTrue(CompanyPlan.PROFESSIONAL.defaultModules().contains(CompanyModule.INBOX));
        assertTrue(CompanyPlan.PROFESSIONAL.defaultModules().contains(CompanyModule.CHANNELS));
        assertFalse(CompanyPlan.BUSINESS.defaultModules().contains(CompanyModule.CARD_FEES));
        assertFalse(CompanyPlan.PROFESSIONAL.defaultModules().contains(CompanyModule.WORKFLOWS));
        assertTrue(CompanyPlan.BUSINESS.defaultModules().contains(CompanyModule.AI_AGENT));
        assertTrue(CompanyPlan.STARTER.defaultModules().contains(CompanyModule.CREDIT_SIMULATOR));
        assertTrue(CompanyPlan.ESSENTIAL.defaultModules().contains(CompanyModule.PATIENT_BILLING));
        assertTrue(CompanyPlan.PROFESSIONAL.defaultModules().contains(CompanyModule.WHATSAPP));
        assertTrue(CompanyPlan.PROFESSIONAL.defaultModules().contains(CompanyModule.TELEGRAM));
        assertTrue(CompanyPlan.BUSINESS.defaultModules().contains(CompanyModule.TELEGRAM));
        assertEquals(EnumSet.allOf(CompanyModule.class), CompanyPlan.ENTERPRISE.defaultModules());
    }

    @Test
    void returnedSetIsACopy() {
        CompanyPlan.ESSENTIAL.defaultModules().add(CompanyModule.AUDIT);
        assertFalse(CompanyPlan.ESSENTIAL.defaultModules().contains(CompanyModule.AUDIT));
    }
}
