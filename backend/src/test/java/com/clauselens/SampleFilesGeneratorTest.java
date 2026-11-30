package com.clauselens;

import com.clauselens.support.SampleDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;

/** Writes the checked-in sample agreements. Run with -Dclauselens.generateSamples=true. */
@EnabledIfSystemProperty(named = "clauselens.generateSamples", matches = "true")
class SampleFilesGeneratorTest {

    @Test
    void writesSampleAgreements() throws Exception {
        Path samples = Path.of("..", "samples");
        Files.createDirectories(samples);

        Files.write(samples.resolve("tenancy-agreement.pdf"), SampleDocuments.pdf(
                """
                RESIDENTIAL TENANCY AGREEMENT

                1. TERM
                The Landlord lets the Property to the Tenant for a fixed term of twelve months
                commencing on the Commencement Date.

                2. RENT
                The Tenant shall pay the Rent in advance on the first day of each calendar month
                by standing order, without deduction or set-off.

                3. DEPOSIT
                The Deposit shall be held by the Landlord and may be applied, at the Landlord's
                sole discretion, against any sums whatsoever owing hereunder.""",
                """
                4. INSPECTION AND ACCESS
                Notwithstanding clause 8, the Landlord may enter the Property at any time during
                the Term where the Landlord reasonably considers that an emergency exists.

                5. INDEMNITY
                The Tenant shall indemnify the Landlord against all liabilities, costs, expenses
                and losses arising from any breach of the Tenant's obligations hereunder.

                6. FORFEITURE
                Time shall be of the essence in relation to the payment of Rent. In the event that
                the Rent remains unpaid for fourteen days, the Landlord may forthwith forfeit the
                Tenancy and re-enter the Property.""",
                """
                7. SEVERABILITY
                If any provision of this Agreement is held to be invalid or unenforceable, the
                remaining provisions shall continue in full force and effect.

                8. VARIATION
                No variation of this Agreement shall be effective unless it is made in writing
                and signed by both parties.

                9. GOVERNING LAW
                This Agreement shall be governed by and construed in accordance with the laws of
                England and Wales."""));

        Files.write(samples.resolve("employment-agreement.docx"), SampleDocuments.docx(
                "EMPLOYMENT AGREEMENT",
                "1. APPOINTMENT. The Employer appoints the Employee as a Research Assistant on the terms and conditions set out in this Agreement.",
                "2. DURATION. The employment shall commence on 1 September and shall continue until terminated in accordance with clause 9.",
                "3. HOURS. The Employee shall work 37 hours per week, and time shall be of the essence in respect of any deadline notified in writing by the Employer.",
                "4. CONFIDENTIALITY. The Employee covenants that they shall not disclose any Confidential Information to any third party during or after the employment.",
                "5. INTELLECTUAL PROPERTY. All Intellectual Property created by the Employee in the course of employment shall vest absolutely in the Employer.",
                "6. INDEMNITY. The Employee shall indemnify the Employer against any loss arising from a breach of this Agreement."));
    }
}
