package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.sales.holiday.application.port.out.HolidayRepository;
import com.becommerce.crm.sales.holiday.domain.CompanyHoliday;
import com.becommerce.crm.sales.scheduling.application.service.HolidayPolicy;
import com.becommerce.crm.shared.calendar.BrazilianHolidays;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Feriados em que a empresa não atende: os dela e, se ela não abre neles, os nacionais. */
@Component
public class CompanyHolidays {

    private final HolidayRepository holidays;
    private final HolidayPolicy holidayPolicy;

    public CompanyHolidays(HolidayRepository holidays, HolidayPolicy holidayPolicy) {
        this.holidays = holidays;
        this.holidayPolicy = holidayPolicy;
    }

    public Predicate<LocalDate> of(UUID companyId) {
        boolean openOnNational = holidayPolicy.openOnHolidays(companyId);
        Set<LocalDate> dates = new HashSet<>();
        Set<MonthDay> yearly = new HashSet<>();
        for (CompanyHoliday h : holidays.findByCompanyId(companyId)) {
            if (h.isBlocksSchedule()) {
                dates.add(h.getDate());
                if (h.isRecurringYearly()) {
                    yearly.add(MonthDay.from(h.getDate()));
                }
            }
        }
        return day -> dates.contains(day) || yearly.contains(MonthDay.from(day))
                || (!openOnNational && BrazilianHolidays.isHoliday(day));
    }
}
