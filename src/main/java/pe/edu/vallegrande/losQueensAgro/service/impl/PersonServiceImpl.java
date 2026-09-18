package pe.edu.vallegrande.losQueensAgro.service.impl;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import pe.edu.vallegrande.losQueensAgro.model.Person;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losQueensAgro.service.PersonService;

import java.time.LocalDateTime;

@Service
public class PersonServiceImpl implements PersonService {

    private final PersonRepository personRepository;

    public PersonServiceImpl(PersonRepository personRepository) {
        this.personRepository = personRepository;
    }

    @Override
    public Flux<Person> findAll() {
        return personRepository.findAll();
    }

    @Override
    public Flux<Person> findByState(String state) {
        String normalizedState = normalizeState(state);
        if ("T".equals(normalizedState)) {
            return findAll();
        }
        return personRepository.findByState(normalizedState);
    }

    @Override
    public Mono<Person> findById(String id) {
        return personRepository.findById(id);
    }

    @Override
    public Mono<Person> save(Person person) {
        String email = safeTrim(person.getEmail());
        String docNum = safeTrim(person.getDocumentNumber());
        String phone = safeTrim(person.getPhone());

        return validateUniques(email, docNum, phone, null)
                .then(Mono.defer(() -> {
                    person.setEmail(email);
                    person.setDocumentNumber(docNum);
                    person.setPhone(phone);
                    person.setState(person.getState() == null ? "A" : safeTrim(person.getState()));
                    person.setCreatedDate(LocalDateTime.now());
                    return personRepository.save(person);
                }));
    }

    @Override
    public Mono<Person> update(String id, Person person) {
        String email = safeTrim(person.getEmail());
        String docNum = safeTrim(person.getDocumentNumber());
        String phone = safeTrim(person.getPhone());

        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(existente -> validateUniques(email, docNum, phone, id)
                        .then(Mono.defer(() -> {
                            existente.setUbigeoCode(safeTrim(person.getUbigeoCode()));
                            existente.setName(safeTrim(person.getName()));
                            existente.setLastName(safeTrim(person.getLastName()));
                            existente.setDocumentType(safeTrim(person.getDocumentType()));
                            existente.setDocumentNumber(docNum);
                            existente.setPhone(phone);
                            existente.setEmail(email);
                            existente.setRole(safeTrim(person.getRole()));
                            existente.setStreet(safeTrim(person.getStreet()));
                            if (person.getPassword() != null && !person.getPassword().isBlank()) {
                                existente.setPassword(safeTrim(person.getPassword()));
                            }
                            if (person.getState() != null) {
                                existente.setState(safeTrim(person.getState()));
                            }
                            existente.setUpdateDate(LocalDateTime.now());

                            return personRepository.save(existente);
                        }))
                );
    }

    @Override
    public Mono<Person> delete(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState("I");
                    person.setDeletedDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

    @Override
    public Mono<Person> restore(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState("A");
                    person.setRestoredDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

    private Mono<Void> validateUniques(String email, String docNum, String phone, String currentId) {
        Mono<Void> emailCheck = email == null ? Mono.empty() : personRepository.findByEmail(email)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El correo electrónico ya está registrado")));

        Mono<Void> docCheck = docNum == null ? Mono.empty() : personRepository.findByDocumentNumber(docNum)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El número de documento ya está registrado")));

        Mono<Void> phoneCheck = phone == null ? Mono.empty() : personRepository.findByPhone(phone)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El número de teléfono ya está registrado")));

        return Mono.when(emailCheck, docCheck, phoneCheck);
    }

    private String normalizeState(String state) {
        if (state == null) return "T";
        switch (state.trim().toLowerCase()) {
            case "t": case "todos": case "all": case "todo": return "T";
            case "a": case "activo": case "activos": return "A";
            case "i": case "inactivo": case "inactivos": return "I";
            default: return state.trim().toUpperCase();
        }
    }

    private String safeTrim(String str) {
        return str == null ? null : str.trim();
    }
}
