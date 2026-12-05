import { useQuery } from '@tanstack/react-query';
import { aiKey, analyzeAi } from '../../api/match';
import type { MatchResponse } from '../../types/match';

export type AiState = 'loading' | 'ready' | 'unavailable';

export function useAiPart(
    result: MatchResponse,
    jobDescription: string | undefined,
): { view: MatchResponse; aiState: AiState } {
    const enabled = !result.aiComplete && !!jobDescription;

    const ai = useQuery({
        queryKey: aiKey(result.checkId),
        queryFn: () =>
            analyzeAi({ resumeText: result.resumeText, jobDescription: jobDescription ?? '' }),
        enabled,
        staleTime: Infinity,
        gcTime: 30 * 60_000,
        retry: false, // never pay for the same AI call twice by accident
        refetchOnWindowFocus: false,
    });

    if (result.aiComplete) return { view: result, aiState: 'ready' };

    if (ai.data?.available) {
        return {
            view: {
                ...result,
                jobTitle: ai.data.jobTitle || result.jobTitle,
                dealbreakers: ai.data.dealbreakers,
                experienceFit: ai.data.experienceFit,
                rewrites: ai.data.rewrites,
                aiComplete: true,
            },
            aiState: 'ready',
        };
    }

    return { view: result, aiState: enabled && ai.isPending ? 'loading' : 'unavailable' };
}