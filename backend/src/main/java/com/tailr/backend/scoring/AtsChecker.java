package com.tailr.backend.scoring;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.tailr.backend.scoring.ResumeSections.Section;

@Component
public class AtsChecker {
    public record Check(String label, boolean passed, String detail) {
    }

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s-]{8,14}\\d");

    public List<Check> check(String resumeText) {
        ResumeSections sections = ResumeSections.parse(resumeText);
        int words = resumeText.isBlank() ? 0 : resumeText.split("\\s+").length;
        long workLines = sections.workText().lines()
                .filter(l -> l.strip().split("\\s+").length >= 6)
                .count();

        return List.of(
                new Check("Email address", EMAIL.matcher(resumeText).find(),
                        "Recruiters and screening software look for an email near the top."),
                new Check("Phone number", PHONE.matcher(resumeText).find(),
                        "Include a phone number with your country code."),
                new Check("Experience section", sections.has(Section.EXPERIENCE),
                        "Use a clear heading such as \"Experience\" so software can find your jobs."),
                new Check("Skills section", sections.has(Section.SKILLS),
                        "A \"Skills\" heading helps software match your skills to the job."),
                new Check("Bullet points under your work", workLines >= 3,
                        "Describe each job or project in a few short bullets."),
                new Check("Length", words >= 200 && words <= 900,
                        words < 200 ? "Your resume looks short (" + words + " words). Aim for one full page."
                                : words > 900 ? "Your resume is long (" + words + " words). Aim for one to two pages."
                                        : "A good length (" + words + " words)."));
    }
}
