package com.examseating;

import com.examseating.entity.ExamRoom;
import com.examseating.repository.BenchRepository;
import com.examseating.repository.CohortRuleRepository;
import com.examseating.repository.ExamRoomRepository;
import com.examseating.repository.RosterBatchRepository;
import com.examseating.repository.SeatingAllocationRepository;
import com.examseating.repository.SeatingRoundRepository;
import com.examseating.repository.StudentIdentitySchemeRepository;
import com.examseating.repository.StudentRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class MultiRosterIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private StudentRepository studentRepository;
    @Autowired private ExamRoomRepository examRoomRepository;
    @Autowired private BenchRepository benchRepository;
    @Autowired private SeatingAllocationRepository allocationRepository;
    @Autowired private SeatingRoundRepository roundRepository;
    @Autowired private StudentIdentitySchemeRepository schemeRepository;
    @Autowired private CohortRuleRepository cohortRuleRepository;
    @Autowired private RosterBatchRepository rosterBatchRepository;

    @BeforeEach
    void cleanDatabase() {
        allocationRepository.deleteAll();
        roundRepository.deleteAll();
        studentRepository.deleteAll();
        examRoomRepository.deleteAll();
        cohortRuleRepository.deleteAll();
        schemeRepository.deleteAll();
        rosterBatchRepository.deleteAll();
    }

    @Test
    @DisplayName("True Multi-Roster: dual independent uploads, isolated schemas, zero false miscellaneous, cross-batch seating, and isolated deletion")
    void testTrueMultiRosterWorkflow() throws Exception {
        // 1. Upload Batch 1: B.Tech students (Roll No, Department, Course, Year/Session, Subject Code)
        byte[] btechBytes = buildBTechWorkbook();
        MockMultipartFile file1 = new MockMultipartFile(
                "file", "btech_students.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", btechBytes);

        mockMvc.perform(multipart("/api/v1/students/imports")
                        .file(file1)
                        .param("batchName", "2024 B.Tech Roster")
                        .param("identityAttributes", "rollno")
                        .param("classmateAttributes", "department,yearsession"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(4));

        // 2. Upload Batch 2: Entrance Test candidates (Reg Number, Stream, Course, Session, Subject Code)
        byte[] entranceBytes = buildEntranceTestWorkbook();
        MockMultipartFile file2 = new MockMultipartFile(
                "file", "entrance_candidates.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", entranceBytes);

        mockMvc.perform(multipart("/api/v1/students/imports")
                        .file(file2)
                        .param("batchName", "2026 Entrance Test")
                        .param("identityAttributes", "regnumber")
                        .param("classmateAttributes", "stream,session"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(4));

        // 3. Verify /api/v1/students/batches reports both batches with independent schemas
        mockMvc.perform(get("/api/v1/students/batches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.name == '2024 B.Tech Roster')].studentCount", hasItem(4)))
                .andExpect(jsonPath("$[?(@.name == '2026 Entrance Test')].studentCount", hasItem(4)))
                .andExpect(jsonPath("$[?(@.name == '2024 B.Tech Roster')].identityAttributes[0]", hasItem("rollno")))
                .andExpect(jsonPath("$[?(@.name == '2026 Entrance Test')].identityAttributes[0]", hasItem("regnumber")));

        // 4. Verify Cohort overview derives buckets for BOTH batches with ZERO false Miscellaneous!
        mockMvc.perform(get("/api/v1/students/cohorts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miscellaneousCount").value(0))
                .andExpect(jsonPath("$.totalStudents").value(8))
                .andExpect(jsonPath("$.buckets[?(@.label == 'Computer Science · 2024')].count", hasItem(2)))
                .andExpect(jsonPath("$.buckets[?(@.label == 'Mechanical · 2024')].count", hasItem(2)))
                .andExpect(jsonPath("$.buckets[?(@.label == 'Life Sciences · Session-Morning')].count", hasItem(2)))
                .andExpect(jsonPath("$.buckets[?(@.label == 'Physical Sciences · Session-Afternoon')].count", hasItem(2)));

        // 5. Create an exam hall
        ExamRoom room = ExamRoom.builder()
                .hallName("Combined Exam Hall")
                .rows(5)
                .columns(4)
                .benchType(ExamRoom.BenchType.DUAL_SEATER)
                .build();
        examRoomRepository.save(room);

        // 6. Generate seating plan seating all 8 students across both batches
        mockMvc.perform(post("/api/v1/seating-plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strictness\":\"NORMAL\",\"clearExisting\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.seated").value(8))
                .andExpect(jsonPath("$.unplaced").value(0));

        // 7. Delete Batch 2 (Entrance Test) independently
        var batches = rosterBatchRepository.findAll();
        var batch2 = batches.stream()
                .filter(b -> "2026 Entrance Test".equals(b.getName()))
                .findFirst()
                .orElseThrow();

        mockMvc.perform(delete("/api/v1/students/batches/" + batch2.getId()))
                .andExpect(status().isNoContent());

        // Verify only 4 students remain in the database (Batch 1 intact)
        assertEquals(4, studentRepository.count());
        mockMvc.perform(get("/api/v1/students/cohorts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(4))
                .andExpect(jsonPath("$.buckets.length()").value(2));
    }

    private byte[] buildBTechWorkbook() throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("BTech");
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue("Roll No");
            h.createCell(1).setCellValue("Name");
            h.createCell(2).setCellValue("Department");
            h.createCell(3).setCellValue("Course");
            h.createCell(4).setCellValue("Year/Session");
            h.createCell(5).setCellValue("Subject Code");

            String[][] rows = {
                    {"2024001", "Aarav Sharma", "Computer Science", "B.Tech", "2024", "MATH101"},
                    {"2024002", "Vihaan Chopra", "Computer Science", "B.Tech", "2024", "MATH101"},
                    {"2024003", "Reyansh Rao", "Mechanical", "B.Tech", "2024", "ME101"},
                    {"2024004", "Ishaan Verma", "Mechanical", "B.Tech", "2024", "ME101"}
            };
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }

    private byte[] buildEntranceTestWorkbook() throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Entrance");
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue("Reg Number");
            h.createCell(1).setCellValue("Candidate Name");
            h.createCell(2).setCellValue("Stream");
            h.createCell(3).setCellValue("Course");
            h.createCell(4).setCellValue("Session");
            h.createCell(5).setCellValue("Subject Code");

            String[][] rows = {
                    {"DEL-2026-1001", "Zubair Deshmukh", "Life Sciences", "Entrance-Test", "Session-Morning", "NAT-101"},
                    {"DEL-2026-1002", "Farhan Iyer", "Life Sciences", "Entrance-Test", "Session-Morning", "NAT-101"},
                    {"DEL-2026-1003", "Alia Sen", "Physical Sciences", "Entrance-Test", "Session-Afternoon", "NAT-201"},
                    {"DEL-2026-1004", "Zoya Yadav", "Physical Sciences", "Entrance-Test", "Session-Afternoon", "NAT-201"}
            };
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }
}
