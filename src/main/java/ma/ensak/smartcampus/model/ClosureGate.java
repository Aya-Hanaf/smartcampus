package ma.ensak.smartcampus.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "closure_gate")
public class ClosureGate {
    public static final int ID = 1;

    @Id
    private Integer id;

    protected ClosureGate() {}

    public ClosureGate(int id) {
        this.id = id;
    }
}
