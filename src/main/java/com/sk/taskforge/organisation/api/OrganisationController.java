package com.sk.taskforge.organisation.api;

import com.sk.taskforge.organisation.application.IOrganisationService;
import com.sk.taskforge.organisation.dto.OrganisationRequestDto;
import com.sk.taskforge.organisation.dto.OrganisationResponseDto;
import com.sk.taskforge.organisation.dto.OrganisationUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/taskforge/organisation")
public class OrganisationController {

    private final IOrganisationService service;

    public OrganisationController(IOrganisationService service) {
        this.service = service;
    }

    @PostMapping
    public OrganisationResponseDto newOrganisation(@Valid @RequestBody OrganisationRequestDto request) {
        return service.addOrganisation(request);
    }

    @GetMapping
    public List<OrganisationResponseDto> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public OrganisationResponseDto get(@PathVariable UUID id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public OrganisationResponseDto update(@PathVariable UUID id, @Valid @RequestBody OrganisationUpdateRequest request) {
        return service.rename(id, request.name());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
