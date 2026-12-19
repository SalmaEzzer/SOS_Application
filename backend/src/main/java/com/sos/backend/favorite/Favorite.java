package com.sos.backend.favorite;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "favorites", schema = "sos")
class Favorite {
    @Embeddable
    record Key(@Column(name="user_id") UUID user, @Column(name="resource_id") UUID resource)
            implements java.io.Serializable {}

    @EmbeddedId Key id;
}
