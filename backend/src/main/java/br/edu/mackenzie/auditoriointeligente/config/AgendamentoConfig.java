package br.edu.mackenzie.auditoriointeligente.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga as tarefas agendadas (ex.: liberação de vagas quando a tolerância de atraso acaba). */
@Configuration
@EnableScheduling
public class AgendamentoConfig {
}
