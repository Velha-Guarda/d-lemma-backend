package com.velhaguarda.dlemma.service;

import com.velhaguarda.dlemma.dto.DilemmaRequestDTO;
import com.velhaguarda.dlemma.dto.InviteRequestDTO;
import com.velhaguarda.dlemma.entity.Dilemma;
import com.velhaguarda.dlemma.entity.User;
import com.velhaguarda.dlemma.entity.UsersChats;
import com.velhaguarda.dlemma.enums.InvitationStatus;
import com.velhaguarda.dlemma.mapper.DilemmaMapper;
import com.velhaguarda.dlemma.repository.DilemmaRepository;
import com.velhaguarda.dlemma.repository.UserRepository;
import com.velhaguarda.dlemma.repository.UsersChatsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * 🤝 TESTE DE INTEGRAÇÃO (LÓGICO)
 * Testa a colaboração entre DilemmaService e InvitationService.
 * Este teste verifica se as duas unidades (create e invite)
 * interagem corretamente com o repositório 'UsersChatsRepository'.
 */
@ExtendWith(MockitoExtension.class)
class DilemmaFlowIntegrationTest {

    // --- Mocks ---
    // Precisamos mockar TODAS as dependências de AMBOS os serviços.
    @Mock
    private DilemmaRepository dilemmaRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UsersChatsRepository usersChatsRepository; // O "estado" compartilhado
    @Mock
    private DilemmaMapper dilemmaMapper;

    // --- Serviços (Classes Alvo) ---
    // Injetamos os mocks em AMBOS os serviços que queremos integrar.
    @InjectMocks
    private DilemmaService dilemmaService;
    @InjectMocks
    private InvitationService invitationService;

    // --- Dados Mock (Setup) ---
    private User mockProfessor;
    private User mockStudent;
    private Dilemma mockDilemma;
    private UUID professorId = UUID.randomUUID();
    private UUID studentId = UUID.randomUUID();
    private int dilemmaId = 1;

    @BeforeEach
    void setUp() {
        // Usando Java puro (sem Lombok)
        mockProfessor = new User();
        mockProfessor.setId(professorId);
        mockProfessor.setEmail("prof@teste.com");

        mockStudent = new User();
        mockStudent.setId(studentId);
        mockStudent.setEmail("aluno@teste.com");

        mockDilemma = new Dilemma();
        mockDilemma.setIdDilemma(dilemmaId);
        mockDilemma.setCreatedAt(LocalDateTime.now());
    }


    @Test
    @DisplayName("[Teste de Integração] Deve criar dilema e convidar aluno em sequência")
    void integrationTest_ProfessorCreatesAndInvitesStudent() {
        // 1. Preparação Mocks - Fluxo 1 (DilemmaService.create)
        DilemmaRequestDTO createRequest = new DilemmaRequestDTO("Integração", professorId);
        when(dilemmaMapper.toEntity(createRequest)).thenReturn(mockDilemma);
        when(dilemmaRepository.save(mockDilemma)).thenReturn(mockDilemma);
        when(userRepository.findById(professorId)).thenReturn(Optional.of(mockProfessor));
        // (Não precisamos mockar o dilemmaMapper.toResponseDTO, pois não testamos o retorno aqui)

        // 2. Preparação Mocks - Fluxo 2 (InvitationService.invite)
        InviteRequestDTO inviteRequest = new InviteRequestDTO(mockStudent.getEmail(), dilemmaId);
        when(userRepository.findByEmail(mockStudent.getEmail())).thenReturn(Optional.of(mockStudent));
        when(dilemmaRepository.findById(dilemmaId)).thenReturn(Optional.of(mockDilemma));

        // 3. Preparação do Captor (para verificar a integração Caixa-Branca)
        // O Captor vai "ouvir" TODAS as chamadas para o 'save' de AMBOS os serviços.
        ArgumentCaptor<UsersChats> captor = ArgumentCaptor.forClass(UsersChats.class);

        // 4. Chamada dos Serviços (Act) - O fluxo de integração
        dilemmaService.create(createRequest);     // Fluxo 1
        invitationService.inviteUserToChat(inviteRequest); // Fluxo 2

        // 5. Verificação da Integração (Assert / Caixa-Branca)
        // Verificamos se o 'save' foi chamado exatamente 2 vezes (um por serviço)
        verify(usersChatsRepository, times(2)).save(captor.capture());

        // 6. Pegamos a lista de TUDO que foi salvo
        List<UsersChats> savedChats = captor.getAllValues();
        assertEquals(2, savedChats.size()); // Confirma que foram 2 saves

        // 7. Verificamos o 1º objeto salvo (do DilemmaService.create)
        UsersChats professorChat = savedChats.get(0);
        assertEquals(professorId, professorChat.getUser().getId());
        assertEquals(InvitationStatus.ACCEPTED, professorChat.getInvitation());

        // 8. Verificamos o 2º objeto salvo (do InvitationService.invite)
        UsersChats studentChat = savedChats.get(1);
        assertEquals(studentId, studentChat.getUser().getId());
        assertEquals(InvitationStatus.PENDING, studentChat.getInvitation());
    }
}