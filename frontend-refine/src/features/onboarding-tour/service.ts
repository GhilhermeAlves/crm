import api from "@/lib/api";

export type TourState = { completed: boolean };

/** Tour de boas-vindas do próprio usuário: aparece uma vez por usuário (V218). */
export const OnboardingTourService = {
  async state(): Promise<TourState> {
    const response = await api.get<TourState>("/me/tour");
    return response.data;
  },
  async finish(skipped: boolean): Promise<TourState> {
    const response = await api.post<TourState>("/me/tour", { skipped });
    return response.data;
  },
};
