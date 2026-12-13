package com.sk.taskforge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sk.taskforge.configs.MyContainers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ImportTestcontainers(MyContainers.class)
class WorkCrudIntegrationTest {

    private static final String ORGANISATIONS = "/taskforge/organisation";
    private static final String PROJECTS = "/taskforge/projects";
    private static final String TASKS = "/taskforge/tasks";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void managesWorkWithoutLoginAndProtectsChildrenOnDelete() throws Exception {
        String email = "owner@example.com";
        send(post("/taskforge/users"), Map.of("name", "Owner", "email", email)).andExpect(status().isOk());
        String owner = id(mvc.perform(get("/taskforge/users/mail").param("email", email)).andExpect(status().isOk()));

        String org = id(send(post(ORGANISATIONS), Map.of("name", "Engineering", "ownerId", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(owner)));
        String other = id(send(post(ORGANISATIONS), Map.of("name", "Product", "ownerId", owner))
                .andExpect(status().isOk()));
        send(put(ORGANISATIONS + "/" + org), Map.of("name", "Product")).andExpect(status().isBadRequest());
        mvc.perform(get(ORGANISATIONS + "/" + org)).andExpect(jsonPath("$.name").value("Engineering"));
        mvc.perform(delete(ORGANISATIONS + "/" + other)).andExpect(status().isNoContent());
        send(put(ORGANISATIONS + "/" + org), Map.of("name", "Product")).andExpect(status().isOk());
        mvc.perform(get(ORGANISATIONS + "/" + org)).andExpect(jsonPath("$.name").value("Product"));
        mvc.perform(get(ORGANISATIONS)).andExpect(jsonPath("$[0].id").value(org));

        String project = id(send(post(PROJECTS), Map.of("title", "API", "organisationId", org))
                .andExpect(status().isCreated()));
        send(put(PROJECTS + "/" + project), Map.of("title", "API v2", "organisationId", org)).andExpect(status().isOk());
        mvc.perform(get(PROJECTS + "/" + project)).andExpect(jsonPath("$.title").value("API v2"));
        mvc.perform(get(PROJECTS).param("organisationId", org)).andExpect(jsonPath("$[0].id").value(project));
        mvc.perform(get(PROJECTS).param("organisationId", UUID.randomUUID().toString())).andExpect(content().json("[]"));

        String task = id(send(post(TASKS), Map.of("title", "Design", "projectId", project))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("TODO")));
        send(put(TASKS + "/" + task), Map.of("title", "Implement", "projectId", project,
                "description", "Add endpoints", "status", "IN_PROGRESS")).andExpect(status().isOk());
        mvc.perform(get(TASKS + "/" + task)).andExpect(jsonPath("$.title").value("Implement"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.description").value("Add endpoints"));
        mvc.perform(get(TASKS).param("projectId", project)).andExpect(jsonPath("$[0].id").value(task));
        mvc.perform(get(TASKS).param("projectId", UUID.randomUUID().toString())).andExpect(content().json("[]"));

        mvc.perform(delete(ORGANISATIONS + "/" + org)).andExpect(status().isConflict());
        mvc.perform(delete(PROJECTS + "/" + project)).andExpect(status().isConflict());
        for (String path : new String[]{TASKS + "/" + task, PROJECTS + "/" + project, ORGANISATIONS + "/" + org}) {
            mvc.perform(delete(path)).andExpect(status().isNoContent());
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
        mvc.perform(get("/taskforge/users/mail").param("email", email)).andExpect(jsonPath("$.id").value(owner));
    }

    @Test
    void rejectsInvalidInputsAndMissingParents() throws Exception {
        UUID missing = UUID.randomUUID();
        send(post(PROJECTS), Map.of("title", " ", "organisationId", missing)).andExpect(status().isBadRequest());
        send(post(TASKS), Map.of("title", "Task")).andExpect(status().isBadRequest());
        send(post(TASKS), Map.of("title", "Task", "projectId", missing, "status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        send(post(PROJECTS), Map.of("title", "API", "organisationId", missing)).andExpect(status().isNotFound());
        send(post(TASKS), Map.of("title", "Task", "projectId", missing)).andExpect(status().isNotFound());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }

    private String id(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray()).required("id").asText();
    }
}
