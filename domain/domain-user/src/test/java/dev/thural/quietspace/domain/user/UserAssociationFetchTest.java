package dev.thural.quietspace.domain.user;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the authentication-path performance invariant: the social graph
 * ({@code followings}/{@code followers}), saved posts and profile settings
 * must stay LAZY so login and token flows never pull them in.
 */
class UserAssociationFetchTest {

    @Test
    void socialGraph_isLazy() throws Exception {
        assertThat(fetchOf("followings")).isEqualTo(FetchType.LAZY);
        assertThat(fetchOf("followers")).isEqualTo(FetchType.LAZY);
    }

    @Test
    void savedPosts_isLazy() throws Exception {
        assertThat(fetchOf("savedPostIds")).isEqualTo(FetchType.LAZY);
    }

    @Test
    void profileSettings_isLazy() throws Exception {
        assertThat(fetchOf("profileSettings")).isEqualTo(FetchType.LAZY);
    }

    private static FetchType fetchOf(String fieldName) throws Exception {
        Field field = User.class.getDeclaredField(fieldName);
        if (field.isAnnotationPresent(ManyToMany.class)) {
            return field.getAnnotation(ManyToMany.class).fetch();
        }
        if (field.isAnnotationPresent(OneToOne.class)) {
            return field.getAnnotation(OneToOne.class).fetch();
        }
        if (field.isAnnotationPresent(ElementCollection.class)) {
            return field.getAnnotation(ElementCollection.class).fetch();
        }
        throw new IllegalStateException("No fetchable association named " + fieldName);
    }
}
