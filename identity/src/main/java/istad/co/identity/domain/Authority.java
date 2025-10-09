package istad.co.identity.domain;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "authorities", indexes = {
        @Index(name = "idx_authorities_name", columnList = "name")
})
public class Authority {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(unique = true, nullable = false, length = 48)
    private String name;

    @Column(length = 256)
    private String description;

    @OneToMany(mappedBy = "authority")
    @JsonBackReference
    private Set<UserAuthority> userAuthorities;
}
