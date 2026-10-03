package dev.thural.quietspace.domain.photo.api;

import java.util.UUID;

/**
 * Consumer-owned port: the photo domain defines the user-profile access it
 * needs, and the user domain provides the adapter.
 *
 * <p>Replaces the former shared-kernel {@code UserProfilePort} (which leaked
 * domain concepts into core). Owning the contract here keeps the Gradle edge
 * one-way ({@code user → photo}); the photo module never depends on the user
 * module at build time.</p>
 */
public interface PhotoUserPort {

    /**
     * Resolve the id of the currently authenticated (signed-in) user.
     *
     * @return id of the signed-in user
     * @throws org.springframework.security.core.userdetails.UsernameNotFoundException if no user is signed in
     */
    UUID currentUserId();

    /**
     * Record an uploaded photo as the user's profile photo.
     *
     * @param userId  the owning user id
     * @param photoId the uploaded photo id
     */
    void setProfilePhoto(UUID userId, UUID photoId);
}
