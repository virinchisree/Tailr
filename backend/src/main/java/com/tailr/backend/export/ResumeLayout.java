package com.tailr.backend.export;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.tailr.backend.scoring.ResumeSections;

/**
 * Works out what each line of the resume is, so both writers lay it out the
 * same way.
 */
final class ResumeLayout {

    enum Kind {
        NAME, CONTACT, HEADING, BULLET, TEXT, GAP
    }

    record Block(Kind kind, String text) {
    }

    private static final Pattern BULLET = Pattern.compile("^[-•*▪●◦–]\\s+");

    private ResumeLayout() {
    }

    static List<Block> parse(String resumeText) {
        List<Block> blocks = new ArrayList<>();
        boolean inHeader = true; // lines between the name and the first heading are contact details
        ResumeSections.Section section = null; // new: the section we're currently in

        for (String raw : resumeText.split("\n")) {
            String line = raw.strip();

            if (line.isEmpty()) {
                if (!blocks.isEmpty() && blocks.getLast().kind() != Kind.GAP)
                    blocks.add(new Block(Kind.GAP, ""));
                continue;
            }
            if (blocks.isEmpty()) {
                blocks.add(new Block(Kind.NAME, line));
                continue;
            }

            ResumeSections.Section heading = ResumeSections.headingOf(line); // new: look it up once
            boolean inlineLabel = line.indexOf(":") >= 0 && !line.substring(line.indexOf(":") + 1).isBlank();
            if (heading != null && (!inlineLabel || inHeader)) { // "Languages: English" inside a section stays one line
                inHeader = false;
                section = heading; // new
                int colon = line.indexOf(':');
                String title = (colon >= 0 ? line.substring(0, colon) : line).replaceAll("^[-•*▪●\\s]+", "").strip();
                blocks.add(new Block(Kind.HEADING, title));
                if (colon >= 0 && !line.substring(colon + 1).isBlank()) {
                    blocks.add(new Block(Kind.TEXT, line.substring(colon + 1).strip())); // "Skills: Java, Spring"
                }
                continue;
            }
            if (inHeader) {
                blocks.add(new Block(Kind.CONTACT, line));
                continue;
            }

            Matcher bullet = BULLET.matcher(line);
            if (bullet.find()) {
                blocks.add(new Block(Kind.BULLET, line.substring(bullet.end())));
            } else if (!blocks.isEmpty() && blocks.getLast().kind() == Kind.BULLET
                    && (Character.isLowerCase(line.charAt(0)) || !blocks.getLast().text().matches(".*[.!?]$"))) {
                // the second half of a bullet a PDF split across two lines
                Block last = blocks.removeLast();
                blocks.add(new Block(Kind.BULLET, last.text() + " " + line));
            } else if (section == ResumeSections.Section.SUMMARY
                    && !blocks.isEmpty() && blocks.getLast().kind() == Kind.TEXT) {
                // new: lines in the summary are one paragraph
                Block last = blocks.removeLast();
                blocks.add(new Block(Kind.TEXT, last.text() + " " + line));
            } else {
                blocks.add(new Block(Kind.TEXT, line));
            }
        }
        return blocks;
    }
}