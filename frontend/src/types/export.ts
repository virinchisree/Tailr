export type PreviewKind = 'NAME' | 'CONTACT' | 'HEADING' | 'BULLET' | 'TEXT' | 'GAP';

export interface PreviewBlock {
    kind: PreviewKind;
    text: string;
}