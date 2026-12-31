package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.smartcampus.timetable.controller.AdminTimetableController;
import com.smartcampus.timetable.service.PortalTimetableService;
import com.smartcampus.timetable.service.TimetableImportService;
import com.smartcampus.timetable.service.TimetableManagementService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class AdminTimetableTemplateTest {

    @Test
    void importTemplateAliasServesCsvAndXlsxTemplates() throws Exception {
        TimetableImportService importService = mock(TimetableImportService.class);
        byte[] csvBytes = "academic_year,department_code,semester,section,day_of_week,period_number,subject_code,faculty_id,classroom_code,class_type\n"
                .getBytes(StandardCharsets.UTF_8);
        byte[] xlsxBytes = new byte[] {0x50, 0x4B, 0x03, 0x04};
        when(importService.generateCsvTemplate()).thenReturn(csvBytes);
        when(importService.generateExcelTemplate()).thenReturn(xlsxBytes);

        AdminTimetableController controller = new AdminTimetableController(
                mock(TimetableManagementService.class),
                importService,
                mock(PortalTimetableService.class),
                Clock.systemUTC()
        );

        ResponseEntity<byte[]> csv = controller.downloadImportTemplateAlias("csv");
        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csv.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(new String(csv.getBody(), StandardCharsets.UTF_8)).contains("academic_year");

        ResponseEntity<byte[]> xlsx = controller.downloadImportTemplateAlias("xlsx");
        assertThat(xlsx.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(xlsx.getHeaders().getContentType().toString()).contains("spreadsheetml.sheet");
        assertThat(xlsx.getBody()).isEqualTo(xlsxBytes);
    }
}
