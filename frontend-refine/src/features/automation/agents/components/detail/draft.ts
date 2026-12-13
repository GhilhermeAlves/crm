import {
  DEFAULT_SETTINGS,
  type AgentProfile,
  type AgentProfileRequest,
  type AgentSettings,
} from "../../types/agents.types";

/** Rascunho editável da tela do agente: perfil + configuração completa. */
export type AgentDraft = AgentProfileRequest & { settings: AgentSettings };

export type DraftProps = {
  agent: AgentProfile;
  draft: AgentDraft;
  onChange: (patch: Partial<AgentDraft>) => void;
  onSettings: (patch: Partial<AgentSettings>) => void;
};

export function toDraft(agent: AgentProfile): AgentDraft {
  const settings = agent.settings ?? DEFAULT_SETTINGS;
  return {
    name: agent.name,
    description: agent.description,
    persona: agent.persona,
    objective: agent.objective,
    tone: agent.tone,
    instructions: agent.instructions,
    avatarCategory: agent.avatarCategory,
    avatarId: agent.avatarId,
    category: agent.category,
    rulesConversation: agent.rulesConversation,
    rulesSystem: agent.rulesSystem,
    rulesVoice: agent.rulesVoice,
    voiceEnabled: agent.voiceEnabled,
    nextAgentProfileId: agent.nextAgentProfileId,
    settings: {
      ...DEFAULT_SETTINGS,
      ...settings,
      behaviorFlags: { ...DEFAULT_SETTINGS.behaviorFlags, ...settings.behaviorFlags },
    },
  };
}

/** Comparação estável para o selo "Salvo". */
export function sameDraft(a: AgentDraft, b: AgentDraft): boolean {
  return JSON.stringify(a) === JSON.stringify(b);
}
