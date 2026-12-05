import { useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { AnalyzingGlyph, ButtonLink, Card, useToast } from '../../components';
import { getCheck } from '../../api/check';
import { matchKey, type CachedMatch } from '../../api/match';
import { applyEdits } from '../../lib/applyEdits';
import { cn } from '../../lib/cn';
import type { CheckPrefill } from '../check/prefill';
import { AtsChecks } from './AtsChecks';
import { Dealbreakers } from './Dealbreakers';
import { DownloadModal } from './DownloadModal';
import { ExperienceFit } from './ExperienceFit';
import { MissingSkills } from './MissingSkills';
import { RewriteList } from './RewriteList';
import { ScoreCard } from './ScoreCard';
import { SkillEvidence } from './SkillEvidence';
import { TopFixes } from './TopFixes';
import { useAiPart } from './useAiPart';
import { useResultEdits } from './useResultEdits';
import styles from './ResultsPage.module.css';

export function ResultsPage() {
    const { checkId = '' } = useParams();

    const query = useQuery({
        queryKey: matchKey(checkId),
        // the Check page fills this cache; a fetch only happens after a refresh or from a saved-check link
        queryFn: async (): Promise<CachedMatch> => {
            const saved = await getCheck(checkId);
            return { result: saved.result, jobDescription: saved.jobDescription };
        },
        staleTime: Infinity,
        retry: false,
    });

    if (query.isPending) {
        return <div className={cn('container', styles.state)}><p className={styles.stateText}>Loading result…</p></div>;
    }

    if (query.isError) {
        return (
            <div className={cn('container', styles.state)}>
                <Card className={styles.stateCard}>
                    <h1 className={styles.stateTitle}>This result isn’t available</h1>
                    <p className={styles.stateText}>
                        Results aren’t stored unless you save them, so they’re lost when the page is refreshed. Run the check again
                        to see it.
                    </p>
                    <ButtonLink to="/check" variant="accent">New check</ButtonLink>
                </Card>
            </div>
        );
    }

    return <ResultsView key={checkId} data={query.data} />;
}

// shown in place of an AI card while the AI part is still running
function AiPendingCard({ title, text }: { title: string; text: string }) {
    return (
        <Card title={title} className={styles.pendingCard} bodyClassName={styles.pendingBody}>
            <div className={styles.pending} role="status">
                <AnalyzingGlyph size={18} />
                <span>{text}</span>
            </div>
        </Card>
    );
}

function ResultsView({ data }: { data: CachedMatch }) {
    const { result, jobDescription } = data;
    // view = the fast result, plus the AI part once it arrives; use it everywhere below
    const { view, aiState } = useAiPart(result, jobDescription);
    const resumeText = view.resumeText;
    const navigate = useNavigate();
    const toast = useToast();
    const edits = useResultEdits(view.rewrites);
    const [downloadOpen, setDownloadOpen] = useState(false);

    const finalText = useMemo(
        () => applyEdits(resumeText, view.rewrites, edits.decisions, edits.addedSkills),
        [resumeText, view.rewrites, edits.decisions, edits.addedSkills],
    );

    const editCount = edits.acceptedSuggestions.length + edits.addedSkills.length;
    const totalSkills = view.matchedSkills.length + view.missingSkills.length;
    const aiLoading = aiState === 'loading';

    const openCheck = (text: string, autoStart: boolean) => {
        const state: CheckPrefill = { resumeText: text, jobDescription, autoStart };
        navigate('/check', { state });
    };

    return (
        <div className={cn('container', styles.page)}>
            <header className={styles.head}>
                <div>
                    <h1 className={styles.title}>{view.jobTitle || 'Results'}</h1>
                    <p className={styles.meta}>
                        {view.matchedSkills.length} of {totalSkills} skills matched · {view.requiredSkills.length} required
                    </p>
                </div>
                <ButtonLink to="/check" variant="secondary" size="sm">New check</ButtonLink>
            </header>

            {aiState === 'unavailable' && (
                <p className={styles.notice} role="status">
                    Rewrites and experience checks aren't available right now. Your score and skills are complete.
                    Try again in a minute.
                </p>
            )}

            <div className={styles.grid}>
                <aside className={styles.side}>
                    <ScoreCard
                        score={view.score}
                        verdict={view.verdict}
                        breakdown={view.breakdown}
                        editCount={editCount}
                        onRecheck={() => openCheck(finalText, true)}
                        onDownload={() => setDownloadOpen(true)}
                        onEdit={() => openCheck(resumeText, false)}
                    />
                </aside>

                <div className={styles.main}>
                    <TopFixes fixes={view.topFixes} />

                    {aiLoading ? (
                        <AiPendingCard title="Dealbreakers" text="Checking the job's requirements…" />
                    ) : (
                        <Dealbreakers items={view.dealbreakers} />
                    )}

                    <MissingSkills
                        missing={view.missingSkills}
                        required={view.requiredSkills}
                        added={edits.addedSkills}
                        onAdd={edits.addSkill}
                        onRemove={edits.removeSkill}
                    />

                    {aiLoading ? (
                        <AiPendingCard title="Suggested rewrites" text="Writing suggestions for your bullets…" />
                    ) : (
                        <RewriteList
                            rewrites={view.rewrites}
                            decisions={edits.decisions}
                            onDecide={edits.decide}
                            onAcceptAll={() => {
                                const n = edits.acceptAll();
                                if (n) toast(`${n} rewrites accepted`);
                            }}
                        />
                    )}

                    {aiLoading ? (
                        <AiPendingCard title="Experience fit" text="Working out your years of experience…" />
                    ) : (
                        <ExperienceFit fit={view.experienceFit} />
                    )}

                    <SkillEvidence evidence={view.skillEvidence} added={edits.addedSkills} />
                    <AtsChecks checks={view.atsChecks} />
                </div>
            </div>
            <DownloadModal
                open={downloadOpen}
                onClose={() => setDownloadOpen(false)}
                text={finalText}
                acceptedSuggestions={edits.acceptedSuggestions}
                addedSkills={edits.addedSkills}
            />
        </div>
    );
}