package br.edu.mackenzie.auditoriointeligente.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.edu.mackenzie.auditoriointeligente.dto.EspacoRequest;
import br.edu.mackenzie.auditoriointeligente.dto.EspacoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Predio;
import br.edu.mackenzie.auditoriointeligente.service.EspacoService;
import br.edu.mackenzie.auditoriointeligente.service.PredioService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/espacos")
public class EspacoController {

    private final EspacoService espacoService;
    private final PredioService predioService;

    public EspacoController(EspacoService espacoService, PredioService predioService) {
        this.espacoService = espacoService;
        this.predioService = predioService;
    }

    @GetMapping
    public List<EspacoResponse> listar() {
        LocalDateTime agora = LocalDateTime.now();
        return espacoService.listarTodos().stream()
                .map(espaco -> EspacoResponse.de(espaco, espacoService.calcularStatusExibicao(espaco, agora)))
                .toList();
    }

    /**
     * Locais livres num período (F03): para o organizador escolher onde fazer a sessão antes de salvar.
     * Ex.: /api/espacos/disponiveis?dataInicio=2026-11-24&horaInicio=19:00&dataFim=2026-11-24&horaFim=21:00
     */
    @GetMapping("/disponiveis")
    public List<EspacoResponse> disponiveis(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horaFim,
            @RequestParam(required = false) Integer capacidadeMinima,
            @RequestParam(required = false) Long ignorarSessaoId) {
        LocalDateTime agora = LocalDateTime.now();
        return espacoService.disponiveis(LocalDateTime.of(dataInicio, horaInicio), LocalDateTime.of(dataFim, horaFim),
                        capacidadeMinima, ignorarSessaoId).stream()
                .map(espaco -> EspacoResponse.de(espaco, espacoService.calcularStatusExibicao(espaco, agora)))
                .toList();
    }

    @GetMapping("/{id}")
    public EspacoResponse buscar(@PathVariable Long id) {
        Espaco espaco = espacoService.buscarPorId(id);
        String status = espacoService.calcularStatusExibicao(espaco, LocalDateTime.now());
        return EspacoResponse.de(espaco, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspacoResponse criar(@RequestBody @Valid EspacoRequest request) {
        Espaco espaco = montarEspaco(request);
        Espaco salvo = espacoService.criar(espaco, request.imagemUrl());
        return EspacoResponse.de(salvo, espacoService.calcularStatusExibicao(salvo, LocalDateTime.now()));
    }

    @PutMapping("/{id}")
    public EspacoResponse atualizar(@PathVariable Long id, @RequestBody @Valid EspacoRequest request) {
        Espaco dados = montarEspaco(request);
        Espaco atualizado = espacoService.atualizar(id, dados, request.imagemUrl(), request.removerImagem());
        return EspacoResponse.de(atualizado, espacoService.calcularStatusExibicao(atualizado, LocalDateTime.now()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        espacoService.excluir(id);
    }

    private Espaco montarEspaco(EspacoRequest request) {
        Espaco espaco = new Espaco(request.nome(), request.tipo());
        if (request.predioId() != null) {
            Predio predio = predioService.buscarPorId(request.predioId());
            espaco.setPredio(predio);
        }
        espaco.setCapacidade(request.capacidade());
        espaco.setRecursos(request.recursos());
        espaco.setPlataformaOnline(request.plataformaOnline());
        espaco.setLinkOnline(request.linkOnline());
        if (request.status() != null) {
            espaco.setStatus(request.status());
        }
        espaco.setObservacao(request.observacao());
        return espaco;
    }
}