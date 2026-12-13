package com.sk.taskforge.organisation.persistence;

import com.sk.taskforge.organisation.domain.OrganisationMembers;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface IOrganisationMemberRepository extends JpaRepository<OrganisationMembers, UUID> {

    @Modifying
    @Query("delete from OrganisationMembers m where m.organisation.id = :id")
    void deleteForOrganisation(UUID id);
}
